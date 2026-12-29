package org.example.infrastructure;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.logging.Logger;

/**
 * Тестовое окружение: эмулятор + Appium-сервер.
 * Поднимается один раз перед тестами и гасится после, чтобы не оставлять процессы висеть.
 *
 * <p>Настройки через системные свойства ({@code mvn test -D...}):
 * <ul>
 *   <li>{@code test.env.autostart=false} — не запускать ничего, использовать внешний Appium и эмулятор;</li>
 *   <li>{@code test.env.keepalive=true} — не гасить окружение после класса (полезно для отладки);</li>
 *   <li>{@code appium.host} / {@code appium.port} — адрес сервера (по умолчанию 127.0.0.1:4723);</li>
 *   <li>{@code appium.plugins} — список плагинов через запятую (по умолчанию пусто: плагины не загружаются);</li>
 *   <li>{@code appium.allow-insecure} — insecure-фичи Appium через запятую; при плагине {@code inspector}
 *       к списку автоматически добавляется {@code *:cors} (без него Appium 4 блокирует запросы со страницы
 *       инспектора), а {@code *:session_discovery} включает список активных сессий в инспекторе;</li>
 *   <li>{@code android.avd} — имя AVD (по умолчанию из ANDROID_AVD или единственный найденный);</li>
 *   <li>{@code android.sdk} — путь к Android SDK (по умолчанию ANDROID_SDK_ROOT/ANDROID_HOME);</li>
 *   <li>{@code android.emulator.shutdown=false} — не закрывать эмулятор после тестов.</li>
 * </ul>
 */
public final class TestEnvironment {

    private static final Logger LOG = Logger.getLogger(TestEnvironment.class.getName());

    private static final String HOST = System.getProperty("appium.host", "127.0.0.1");
    private static final int PORT = Integer.getInteger("appium.port", 4723);
    private static final List<String> PLUGINS = Arrays.stream(System.getProperty("appium.plugins", "").split(","))
            .map(String::trim)
            .filter(item -> !item.isEmpty())
            .toList();
    private static final String ALLOW_INSECURE = resolveAllowInsecure();
    private static final boolean AUTOSTART = Boolean.parseBoolean(System.getProperty("test.env.autostart", "true"));
    private static final boolean EMULATOR_AUTOSTART =
            Boolean.parseBoolean(System.getProperty("android.emulator.autostart", "true"));
    private static final boolean EMULATOR_SHUTDOWN =
            Boolean.parseBoolean(System.getProperty("android.emulator.shutdown", "true"));
    private static final boolean KEEPALIVE = Boolean.parseBoolean(System.getProperty("test.env.keepalive", "false"));

    private static AppiumServer server;
    private static AndroidEmulator emulator;
    private static boolean started;
    private static Thread shutdownHook;

    private TestEnvironment() {
    }

    public static synchronized void ensureStarted() {
        if (started) {
            return;
        }
        started = true;
        shutdownHook = new Thread(TestEnvironment::stopAll, "test-environment-shutdown");
        Runtime.getRuntime().addShutdownHook(shutdownHook);
        Path logs = Paths.get("target");
        try {
            if (AUTOSTART) {
                Path sdk = detectSdk();
                emulator = new AndroidEmulator(sdk, resolveAvd(sdk), logs.resolve("emulator.log"));
                if (EMULATOR_AUTOSTART) {
                    emulator.start();
                }
                server = new AppiumServer(HOST, PORT, PLUGINS, ALLOW_INSECURE, logs.resolve("appium-server.log"),
                        resolveAppiumHome(), sdk);
                server.start();
                if (PLUGINS.contains("inspector")) {
                    LOG.info(() -> "Окружение готово. Inspector: " + server.inspectorUrl());
                } else {
                    LOG.info("Окружение готово");
                }
            } else {
                LOG.info("test.env.autostart=false — Appium и эмулятор не запускаются, используется внешнее окружение");
                emulator = externalEmulator(logs);
            }
        } catch (RuntimeException | Error e) {
            stopAll();
            throw e;
        }
    }

    /**
     * Эмулятор, который уже был запущен до тестов: сами тесты его не поднимают, но после прогона гасят,
     * чтобы не оставлять открытое окно. Если SDK или AVD не найдены, гасить нечего.
     */
    private static AndroidEmulator externalEmulator(Path logs) {
        try {
            Path sdk = detectSdk();
            String avd;
            try {
                avd = resolveAvd(sdk);
            } catch (IllegalStateException e) {
                LOG.warning(() -> "AVD не определён (" + e.getMessage()
                        + "), внешний эмулятор будет остановлен по adb-серийнику");
                avd = "";
            }
            AndroidEmulator candidate = new AndroidEmulator(sdk, avd, logs.resolve("emulator.log"));
            if (candidate.isOnline()) {
                LOG.info("Найден внешний эмулятор — после тестов он будет остановлен");
                return candidate;
            }
            return null;
        } catch (RuntimeException e) {
            LOG.warning(() -> "Внешний эмулятор не найден, гасить нечего: " + e.getMessage());
            return null;
        }
    }

    public static synchronized void shutdownAfterClass() {
        if (KEEPALIVE) {
            LOG.info("test.env.keepalive=true — окружение остаётся запущенным до конца JVM");
            return;
        }
        stopAll();
    }

    /**
     * Останавливает Appium и всегда гасит эмулятор — в том числе тот, что был запущен до тестов.
     * Эмулятор можно оставить живым явно: {@code -Dandroid.emulator.shutdown=false} или {@code test.env.keepalive=true}.
     */
    private static synchronized void stopAll() {
        if (!started) {
            return;
        }
        started = false;
        if (server != null) {
            server.stop();
            server = null;
        }
        if (emulator != null) {
            if (EMULATOR_SHUTDOWN) {
                emulator.stop();
            } else {
                LOG.info("android.emulator.shutdown=false — эмулятор остаётся запущенным");
            }
            emulator = null;
        }
        if (shutdownHook != null) {
            try {
                Runtime.getRuntime().removeShutdownHook(shutdownHook);
            } catch (IllegalStateException e) {
                // JVM уже завершается — хук снимать не нужно
            }
            shutdownHook = null;
        }
    }

    private static String resolveAvd(Path sdk) {
        String fromProperty = System.getProperty("android.avd");
        if (fromProperty != null && !fromProperty.isBlank()) {
            return fromProperty.trim();
        }
        String fromEnv = System.getenv("ANDROID_AVD");
        if (fromEnv != null && !fromEnv.isBlank()) {
            return fromEnv.trim();
        }
        List<String> avds = listAvds(sdk);
        if (avds.size() == 1) {
            LOG.info(() -> "AVD выбран автоматически: " + avds.getFirst());
            return avds.getFirst();
        }
        if (avds.isEmpty()) {
            return "";
        }
        throw new IllegalStateException("Найдено несколько AVD " + avds
                + ". Укажите нужный через -Dandroid.avd=<имя>");
    }

    private static List<String> listAvds(Path sdk) {
        Path emulator = sdk.resolve("emulator").resolve(Os.isWindows() ? "emulator.exe" : "emulator");
        if (!Files.exists(emulator)) {
            return List.of();
        }
        try {
            Process process = new ProcessBuilder(emulator.toString(), "-list-avds")
                    .redirectErrorStream(true)
                    .start();
            String output = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
            if (!process.waitFor(20, TimeUnit.SECONDS)) {
                process.destroyForcibly();
                return List.of();
            }
            List<String> avds = new ArrayList<>();
            output.lines()
                    .map(String::trim)
                    .filter(line -> !line.isEmpty())
                    .forEach(avds::add);
            return avds;
        } catch (IOException e) {
            LOG.warning(() -> "Не удалось получить список AVD: " + e.getMessage());
            return List.of();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return List.of();
        }
    }

    private static Path detectSdk() {
        String fromProperty = System.getProperty("android.sdk");
        if (fromProperty != null && !fromProperty.isBlank()) {
            return Paths.get(fromProperty.trim());
        }
        List<String> candidates = new ArrayList<>();
        for (String env : new String[]{"ANDROID_SDK_ROOT", "ANDROID_HOME"}) {
            String value = System.getenv(env);
            if (value != null && !value.isBlank()) {
                candidates.add(value);
            }
        }
        String home = System.getProperty("user.home", "");
        if (Os.isWindows()) {
            String localAppData = System.getenv("LOCALAPPDATA");
            if (localAppData != null) {
                candidates.add(localAppData + "\\Android\\Sdk");
            }
        } else {
            candidates.add(home + "/Android/Sdk");
            candidates.add(home + "/Library/Android/sdk");
        }
        for (String candidate : candidates) {
            Path sdk = Paths.get(candidate);
            if (Files.isDirectory(sdk.resolve("platform-tools"))) {
                return sdk;
            }
        }
        throw new IllegalStateException("Android SDK не найден. Укажите путь через -Dandroid.sdk=<путь> "
                + "или переменную окружения ANDROID_HOME");
    }

    /**
     * Insecure-фичи перечислены пользователем; для плагина inspector CORS добавляется принудительно —
     * на Appium 4 страница /inspector иначе не может отправлять на сервер изменяющие запросы.
     */
    private static String resolveAllowInsecure() {
        String configured = System.getProperty("appium.allow-insecure", "");
        if (!PLUGINS.contains("inspector")) {
            return configured.trim();
        }
        Set<String> features = new LinkedHashSet<>();
        Arrays.stream(configured.split(","))
                .map(String::trim)
                .filter(feature -> !feature.isEmpty())
                .forEach(features::add);
        features.add("*:cors");
        return String.join(",", features);
    }

    private static Path resolveAppiumHome() {
        String fromProperty = System.getProperty("appium.home");
        if (fromProperty != null && !fromProperty.isBlank()) {
            return Paths.get(fromProperty.trim());
        }
        return Paths.get(System.getProperty("user.home", "."), ".appium");
    }
}
