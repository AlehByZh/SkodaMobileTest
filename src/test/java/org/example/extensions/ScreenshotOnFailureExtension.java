package org.example.extensions;

import io.appium.java_client.AppiumDriver;
import io.qameta.allure.Allure;
import org.junit.jupiter.api.extension.ExtensionContext;
import org.junit.jupiter.api.extension.TestExecutionExceptionHandler;
import org.openqa.selenium.OutputType;
import org.openqa.selenium.TakesScreenshot;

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
            byte[] screenshot = ((TakesScreenshot) driver).getScreenshotAs(OutputType.BYTES);
            Allure.addAttachment("Скриншот при падении", "image/png",
                    new ByteArrayInputStream(screenshot), "png");
        } catch (RuntimeException e) {
            Allure.addAttachment("Скриншот недоступен", e.toString());
        }
    }

    private void attachPageSource(AppiumDriver driver) {
        try {
            Allure.addAttachment("Page source при падении", "text/xml", driver.getPageSource(), "xml");
        } catch (RuntimeException e) {
            Allure.addAttachment("Page source недоступен", e.toString());
        }
    }
}
