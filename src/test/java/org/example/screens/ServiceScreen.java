package org.example.screens;

import io.appium.java_client.AppiumBy;
import io.appium.java_client.AppiumDriver;
import io.qameta.allure.Step;
import org.openqa.selenium.By;

public class ServiceScreen extends BaseScreen {

    // Карточка Калькулятор ТО
    private static final By SERVICE_CALCULATOR_CARD = AppiumBy.id("ru.skoda.service:id/cardViewTwoCalculatorTS");

    public ServiceScreen(AppiumDriver driver) {
        super(driver);
    }

    @Step("Проверка видимости карточки Калькулятор ТО")
    public boolean isCalculatorVisible() {
        boolean visible = isVisible(SERVICE_CALCULATOR_CARD);
        log.info("Карточка 'Калькулятор ТО' отображается: {}", visible);
        return visible;
    }
}
