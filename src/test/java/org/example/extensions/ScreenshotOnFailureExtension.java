package org.example.extensions;

import io.appium.java_client.AppiumDriver;
import io.qameta.allure.Allure;
import io.qameta.allure.AttachmentOptions;
import org.jspecify.annotations.NullMarked;
import org.junit.jupiter.api.extension.ExtensionContext;
import org.junit.jupiter.api.extension.TestExecutionExceptionHandler;
import org.openqa.selenium.OutputType;

import java.io.ByteArrayInputStream;
import java.util.function.Supplier;

/**
 * Прикладывает к упавшему тесту скриншот и page source, чтобы разбор падения не требовал повторного прогона.
 * Срабатывает в момент исключения — драйвер ещё жив, {@code @AfterEach} не успел его закрыть.
 */
public class ScreenshotOnFailureExtension implements TestExecutionExceptionHandler {

    private final Supplier<AppiumDriver> driverSupplier;

    public ScreenshotOnFailureExtension(Supplier<AppiumDriver> driverSupplier) {
        this.driverSupplier = driverSupplier;
    }

    @Override
    @NullMarked
    public void handleTestExecutionException(ExtensionContext context, Throwable throwable) throws Throwable {
        AppiumDriver driver = driverSupplier.get();
        if (driver != null) {
            attachScreenshot(driver);
            attachPageSource(driver);
        }
        throw throwable;
    }

    private void attachScreenshot(AppiumDriver driver) {
        try {
            byte[] screenshot = driver.getScreenshotAs(OutputType.BYTES);
            Allure.attachment("Скриншот при падении", "image/png",
                    new ByteArrayInputStream(screenshot), AttachmentOptions.withFileExtension("png"));
        } catch (RuntimeException e) {
            Allure.attachment("Скриншот недоступен", e.toString());
        }
    }

    private void attachPageSource(AppiumDriver driver) {
        try {
            String pageSource = driver.getPageSource();
            if (pageSource != null) {
                Allure.attachment("Page source при падении", "text/xml", pageSource,
                        AttachmentOptions.withFileExtension("xml"));
            } else {
                Allure.attachment("Page source недоступен", "driver.getPageSource() вернул null");
            }
        } catch (RuntimeException e) {
            Allure.attachment("Page source недоступен", e.toString());
        }
    }
}
