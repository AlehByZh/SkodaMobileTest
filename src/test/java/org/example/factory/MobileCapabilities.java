package org.example.factory;

import io.appium.java_client.android.options.UiAutomator2Options;
import io.appium.java_client.ios.options.XCUITestOptions;
import io.appium.java_client.remote.AutomationName;
import io.appium.java_client.remote.MobilePlatform;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.Duration;

public final class MobileCapabilities {

    private static final Path DEFAULT_ANDROID_APK =
            Paths.get("src", "test", "resources", "app", "Skoda_1.0.16.apk");
    private static final Path DEFAULT_IOS_IPA =
            Paths.get("src", "test", "resources", "app", "Skoda_1.0.16.ipa");

    private MobileCapabilities() {
    }

    public static UiAutomator2Options getAndroidCapabilities() {
        Path appPath = resolveAppPath("app.path", DEFAULT_ANDROID_APK, "APK");
        String deviceName = System.getProperty("android.device.name", "Android Emulator").trim();
        String udid = System.getProperty("android.udid", "").trim();
        String appWaitActivity = System.getProperty("android.app.waitActivity", "").trim();
        boolean noReset = Boolean.parseBoolean(System.getProperty("android.noReset", "true"));

        var cap = new UiAutomator2Options()
                .setPlatformName(MobilePlatform.ANDROID)
                .setDeviceName(deviceName)
                .setAutomationName(AutomationName.ANDROID_UIAUTOMATOR2)
                .setApp(appPath.toString())
                .setAutoGrantPermissions(true)
                .setNoReset(noReset)
                .setNewCommandTimeout(Duration.ofMinutes(3));

        if (noReset) {
            cap.setCapability("appium:forceAppLaunch", true);
        }
        cap.setCapability("appium:settings[waitForIdleTimeout]", 100);
        if (!udid.isEmpty()) {
            cap.setUdid(udid);
        }
        if (!appWaitActivity.isEmpty()) {
            cap.setAppWaitActivity(appWaitActivity);
        }
        return cap;
    }

    public static XCUITestOptions getIosCapabilities() {
        Path appPath = resolveAppPath("ios.app.path", DEFAULT_IOS_IPA, "IPA");
        String deviceName = System.getProperty("ios.device.name", "iPhone_11").trim();
        String udid = System.getProperty("ios.udid", "").trim();

        var cap = new XCUITestOptions()
                .setPlatformName(MobilePlatform.IOS)
                .setDeviceName(deviceName)
                .setAutomationName(AutomationName.IOS_XCUI_TEST)
                .setApp(appPath.toString())
                .setNewCommandTimeout(Duration.ofMinutes(3));

        if (!udid.isEmpty()) {
            cap.setUdid(udid);
        }
        return cap;
    }

    private static Path resolveAppPath(String propertyName, Path defaultPath, String label) {
        String configured = System.getProperty(propertyName, "").trim();
        Path path = (configured.isEmpty() ? defaultPath : Paths.get(configured))
                .toAbsolutePath()
                .normalize();
        if (!Files.isRegularFile(path)) {
            throw new IllegalStateException(label + " не найден: " + path
                    + ". Укажите корректный путь через -D" + propertyName + "=<путь>");
        }
        return path;
    }
}
