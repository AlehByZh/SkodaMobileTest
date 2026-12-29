package org.example.factory;

import io.appium.java_client.AppiumDriver;
import io.appium.java_client.android.AndroidDriver;
import io.appium.java_client.ios.IOSDriver;
import io.qameta.allure.Step;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.net.MalformedURLException;
import java.net.URI;
import java.net.URL;
import java.util.Objects;

public final class MobileFactory {

    private static final Logger LOG = LoggerFactory.getLogger(MobileFactory.class);

    private MobileFactory() {
    }

    public static AppiumDriver getDriver(Platform platform) {
        return switch (Objects.requireNonNull(platform, "Платформа не задана")) {
            case ANDROID -> getAndroidDriver();
            case IOS -> getIosDriver();
        };
    }

    @Step("Инициализация драйвера для платформы Android")
    public static AndroidDriver getAndroidDriver() {
        URL url = serverUrl();
        LOG.info("Инициализация AndroidDriver на {}", url);
        return new AndroidDriver(url, MobileCapabilities.getAndroidCapabilities());
    }

    @Step("Инициализация драйвера для платформы iOS")
    public static IOSDriver getIosDriver() {
        URL url = serverUrl();
        LOG.info("Инициализация IOSDriver на {}", url);
        return new IOSDriver(url, MobileCapabilities.getIosCapabilities());
    }

    private static URL serverUrl() {
        String host = System.getProperty("appium.host", "127.0.0.1").trim();
        int port = Integer.getInteger("appium.port", 4723);
        try {
            return URI.create("http://" + host + ":" + port + "/").toURL();
        } catch (MalformedURLException e) {
            throw new IllegalStateException("Некорректный URL Appium-сервера: " + host + ":" + port, e);
        }
    }
}
