package org.example.infrastructure;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.URI;
import java.net.URL;
import java.net.HttpURLConnection;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Logger;

/**
 * Запуск локального Appium-сервера (плагины — только если перечислены в appium.plugins) и ожидание готовности.
 * Если порт уже занят, сервер не запускается: считается, что он поднят снаружи (тогда плагины не гарантируются).
 */
final class AppiumServer {

    private static final Logger LOG = Logger.getLogger(AppiumServer.class.getName());
    private static final int STARTUP_TIMEOUT_SECONDS = 120;

    private final String host;
    private final int port;
    private final List<String> plugins;
    private final String allowInsecure;
    private final Path logFile;
    private final Path appiumHome;
    private final Path androidSdk;
    private Process process;

    AppiumServer(String host, int port, List<String> plugins, String allowInsecure, Path logFile,
                 Path appiumHome, Path androidSdk) {
        this.host = host;
        this.port = port;
        this.plugins = List.copyOf(plugins);
        this.allowInsecure = allowInsecure;
        this.logFile = logFile;
        this.appiumHome = appiumHome;
        this.androidSdk = androidSdk;
    }

    boolean isListening() {
        try (Socket socket = new Socket()) {
            socket.connect(new InetSocketAddress(host, port), 500);
            return true;
        } catch (IOException e) {
            return false;
        }
    }

    String inspectorUrl() {
        return "http://" + host + ":" + port + "/inspector";
    }

    void start() {
        if (isListening()) {
            LOG.info(() -> "Appium уже слушает " + host + ":" + port + " — используется существующий сервер");
            return;
        }
        LOG.info(() -> "Запуск Appium: " + host + ":" + port
                + (plugins.isEmpty() ? "" : ", плагины " + plugins)
                + (allowInsecure.isEmpty() ? "" : ", allow-insecure " + allowInsecure));
        verifyPluginsInstalled();
        try {
            Files.createDirectories(logFile.getParent());
            List<String> command = new ArrayList<>();
            if (Os.isWindows()) {
                command.add("cmd.exe");
                command.add("/c");
            }
            command.add("appium");
            command.add("--address");
            command.add(host);
            command.add("--port");
            command.add(String.valueOf(port));
            if (!plugins.isEmpty()) {
                command.add("--use-plugins=" + String.join(",", plugins));
            }
            if (!allowInsecure.isEmpty()) {
                command.add("--allow-insecure=" + allowInsecure);
            }
            command.add("--log");
            command.add(logFile.toString());

            ProcessBuilder builder = new ProcessBuilder(command)
                    .redirectErrorStream(true)
                    .redirectOutput(ProcessBuilder.Redirect.appendTo(logFile.toFile()));
            builder.environment().put("APPIUM_HOME", appiumHome.toString());
            builder.environment().put("ANDROID_HOME", androidSdk.toString());
            builder.environment().put("ANDROID_SDK_ROOT", androidSdk.toString());
            process = builder.start();
            waitUntilReady();
        } catch (IOException e) {
            throw new IllegalStateException("Не удалось запустить Appium-сервер", e);
        }
    }

    void stop() {
        if (process == null || !process.isAlive()) {
            return;
        }
        LOG.info("Остановка Appium-сервера");
        process.descendants().forEach(ProcessHandle::destroy);
        process.destroy();
        try {
            if (!process.waitFor(15, java.util.concurrent.TimeUnit.SECONDS)) {
                process.descendants().forEach(ProcessHandle::destroyForcibly);
                process.destroyForcibly();
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            process.destroyForcibly();
        }
    }

    private void verifyPluginsInstalled() {
        if (plugins.isEmpty()) {
            return;
        }
        List<String> command = new ArrayList<>();
        if (Os.isWindows()) {
            command.add("cmd.exe");
            command.add("/c");
        }
        command.add("appium");
        command.add("plugin");
        command.add("list");
        command.add("--installed");
        try {
            Process listProcess = new ProcessBuilder(command)
                    .redirectErrorStream(true)
                    .start();
            String output = "";
            if (listProcess.waitFor(60, java.util.concurrent.TimeUnit.SECONDS)) {
                output = new String(listProcess.getInputStream().readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
            } else {
                listProcess.destroyForcibly();
            }
            for (String plugin : plugins) {
                if (!output.contains(plugin)) {
                    throw new IllegalStateException("Appium-плагин '" + plugin + "' не установлен. "
                            + "Установите его: appium plugin install --source=npm " + plugin
                            + System.lineSeparator() + "Установленные плагины:" + System.lineSeparator() + output.trim());
                }
            }
        } catch (java.io.IOException e) {
            throw new IllegalStateException("Не удалось вызвать 'appium plugin list'. Проверьте, что Appium есть в PATH", e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Проверка плагинов Appium прервана", e);
        }
    }

    private void waitUntilReady() {
        long deadline = System.currentTimeMillis() + STARTUP_TIMEOUT_SECONDS * 1000L;
        while (System.currentTimeMillis() < deadline) {
            if (!process.isAlive()) {
                throw new IllegalStateException("Appium завершился при старте, см. лог " + logFile
                        + System.lineSeparator() + LogTail.of(logFile));
            }
            if (isReady()) {
                if (plugins.contains("inspector")) {
                    LOG.info(() -> "Appium готов. Inspector: " + inspectorUrl());
                } else {
                    LOG.info("Appium готов");
                }
                return;
            }
            sleep(500);
        }
        throw new IllegalStateException("Appium не поднялся за " + STARTUP_TIMEOUT_SECONDS + " с, см. лог " + logFile
                + System.lineSeparator() + LogTail.of(logFile));
    }

    private boolean isReady() {
        try {
            URL url = URI.create("http://" + host + ":" + port + "/status").toURL();
            HttpURLConnection connection = (HttpURLConnection) url.openConnection();
            connection.setConnectTimeout(1000);
            connection.setReadTimeout(2000);
            try {
                return connection.getResponseCode() == 200;
            } finally {
                connection.disconnect();
            }
        } catch (IOException e) {
            return false;
        }
    }

    private static void sleep(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Ожидание Appium прервано", e);
        }
    }
}
