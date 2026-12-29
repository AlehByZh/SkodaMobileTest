package org.example.infrastructure;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.TimeUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Запуск Android-эмулятора через {@code emulator -avd}, ожидание полной загрузки ОС и гарантированное завершение.
 * Если устройство уже подключено, второй эмулятор не поднимается, но при остановке гасится и уже запущенный.
 */
final class AndroidEmulator {

    private static final Logger LOG = LoggerFactory.getLogger(AndroidEmulator.class);
    private static final int BOOT_TIMEOUT_SECONDS = 300;
    private static final int SHUTDOWN_TIMEOUT_SECONDS = 60;

    private final Path sdk;
    private final String avdName;
    private final Path logFile;
    private Process process;

    AndroidEmulator(Path sdk, String avdName, Path logFile) {
        this.sdk = sdk;
        this.avdName = avdName;
        this.logFile = logFile;
    }

    boolean isOnline() {
        return onlineSerial().isPresent();
    }

    void start() {
        if (isOnline()) {
            LOG.info("Эмулятор уже запущен — новый не поднимается");
            return;
        }
        if (avdName.isBlank()) {
            throw new IllegalStateException(
                    "Не найден AVD. Укажите его через -Dandroid.avd=<имя> (список: emulator -list-avds)");
        }
        Path emulator = emulatorBinary();
        if (!Files.exists(emulator)) {
            throw new IllegalStateException("Не найден эмулятор: " + emulator + ". Проверьте ANDROID_HOME");
        }
        LOG.info("Запуск эмулятора {}", avdName);
        try {
            Files.createDirectories(logFile.getParent());
            process = new ProcessBuilder(emulator.toString(), "-avd", avdName)
                    .redirectErrorStream(true)
                    .redirectOutput(ProcessBuilder.Redirect.appendTo(logFile.toFile()))
                    .start();
        } catch (IOException e) {
            throw new IllegalStateException("Не удалось запустить эмулятор " + avdName, e);
        }
        waitUntilBooted();
    }

    /**
     * Гасит эмулятор и дожидается, пока исчезнут и устройство в adb, и процессы эмулятора.
     * После {@code adb emu kill} эмулятор ещё несколько секунд дописывает снапшот и запускает
     * служебные процессы, поэтому просто отправить kill недостаточно — иначе после тестов остаётся «хвост».
     */
    void stop() {
        long pid = process != null && process.isAlive() ? process.pid() : relatedPid();
        boolean running = emulatorSerial().isPresent() || !relatedProcesses(pid).isEmpty();
        if (!running) {
            LOG.info("Эмулятор не запущен — останавливать нечего");
            return;
        }
        LOG.info("Остановка эмулятора {}", avdName);
        emulatorSerial().ifPresent(serial -> adb("-s", serial, "emu", "kill"));
        if (process != null) {
            try {
                process.waitFor(30, TimeUnit.SECONDS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
        awaitDevicesGone();
        awaitProcessesGone(pid);
        LOG.info("Эмулятор остановлен");
    }

    private void waitUntilBooted() {
        long deadline = System.currentTimeMillis() + BOOT_TIMEOUT_SECONDS * 1000L;
        while (System.currentTimeMillis() < deadline) {
            if (process != null && !process.isAlive()) {
                throw new IllegalStateException("Эмулятор завершился при старте, см. лог " + logFile
                        + System.lineSeparator() + LogTail.of(logFile));
            }
            Optional<String> serial = emulatorSerial().or(this::onlineSerial);
            if (serial.isPresent()
                    && "1".equals(adb("-s", serial.get(), "shell", "getprop", "sys.boot_completed").trim())) {
                LOG.info("Эмулятор загружен и готов к работе");
                return;
            }
            sleep(1000);
        }
        throw new IllegalStateException("Эмулятор не загрузился за " + BOOT_TIMEOUT_SECONDS + " с, см. лог " + logFile
                + System.lineSeparator() + LogTail.of(logFile));
    }

    private void awaitDevicesGone() {
        long deadline = System.currentTimeMillis() + SHUTDOWN_TIMEOUT_SECONDS * 1000L;
        while (emulatorSerial().isPresent() && System.currentTimeMillis() < deadline) {
            sleep(500);
        }
        if (emulatorSerial().isPresent()) {
            LOG.warn("Устройство всё ещё в состоянии device после emu kill — завершаю процессы принудительно");
        }
    }

    private void awaitProcessesGone(long pid) {
        long deadline = System.currentTimeMillis() + SHUTDOWN_TIMEOUT_SECONDS * 1000L;
        while (!relatedProcesses(pid).isEmpty() && System.currentTimeMillis() < deadline) {
            sleep(500);
        }
        List<ProcessHandle> leftovers = relatedProcesses(pid);
        if (!leftovers.isEmpty()) {
            LOG.warn("Принудительное завершение процессов эмулятора: {}", leftovers.size());
            leftovers.forEach(handle -> {
                handle.descendants().forEach(ProcessHandle::destroyForcibly);
                handle.destroyForcibly();
            });
            sleep(2000);
        }
    }

    /**
     * PID эмулятора, если его запускали не мы: ищется по командной строке с именем AVD.
     */
    private long relatedPid() {
        return ProcessHandle.allProcesses()
                .filter(ProcessHandle::isAlive)
                .filter(handle -> handle.info().commandLine()
                        .map(command -> command.contains("-avd " + avdName))
                        .orElse(false))
                .mapToLong(ProcessHandle::pid)
                .findFirst()
                .orElse(-1L);
    }

    /**
     * Процессы этого эмулятора: сам {@code emulator}/{@code qemu-system} и служебные {@code emulator -kill <pid>},
     * которые эмулятор запускает при выключении.
     */
    private List<ProcessHandle> relatedProcesses(long pid) {
        return ProcessHandle.allProcesses()
                .filter(ProcessHandle::isAlive)
                .filter(handle -> handle.info().commandLine()
                        .map(command -> isRelated(command, pid))
                        .orElse(false))
                .toList();
    }

    private boolean isRelated(String command, long pid) {
        boolean emulatorProcess = command.contains("emulator.exe")
                || command.contains("/emulator ")
                || command.contains("qemu-system");
        if (!emulatorProcess) {
            return false;
        }
        if (!avdName.isBlank() && command.contains("-avd " + avdName)) {
            return true;
        }
        return pid > 0 && command.contains("-kill " + pid);
    }

    /**
     * Серийник именно эмулятора: при остановке физические устройства не трогаются,
     * даже если они подключены параллельно.
     */
    private Optional<String> emulatorSerial() {
        return adb("devices").lines()
                .map(String::trim)
                .filter(line -> line.endsWith("\tdevice"))
                .map(line -> line.split("\\s+")[0])
                .filter(serial -> serial.startsWith("emulator-"))
                .findFirst();
    }

    private Optional<String> onlineSerial() {
        return adb("devices").lines()
                .map(String::trim)
                .filter(line -> line.endsWith("\tdevice"))
                .map(line -> line.split("\\s+")[0])
                .findFirst();
    }

    private Path emulatorBinary() {
        return sdk.resolve("emulator").resolve(Os.isWindows() ? "emulator.exe" : "emulator");
    }

    private String adb(String... args) {
        Path adb = sdk.resolve("platform-tools").resolve(Os.isWindows() ? "adb.exe" : "adb");
        String[] command = new String[args.length + 1];
        command[0] = adb.toString();
        System.arraycopy(args, 0, command, 1, args.length);
        try {
            Process adbProcess = new ProcessBuilder(command).redirectErrorStream(true).start();
            String output = new String(adbProcess.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
            if (!adbProcess.waitFor(20, TimeUnit.SECONDS)) {
                adbProcess.destroyForcibly();
                return "";
            }
            return output;
        } catch (IOException e) {
            throw new IllegalStateException("Не удалось выполнить adb " + String.join(" ", args)
                    + ". Проверьте " + adb, e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Вызов adb прерван", e);
        }
    }

    private static void sleep(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Ожидание эмулятора прервано", e);
        }
    }
}
