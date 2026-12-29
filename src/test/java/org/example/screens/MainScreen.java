package org.example.screens;

import io.appium.java_client.AppiumBy;
import io.appium.java_client.AppiumDriver;
import io.qameta.allure.Step;
import org.openqa.selenium.By;

public class MainScreen extends BaseScreen {

    // Кнопка Домой
    private static final By MAIN_HOME_BUTTON = AppiumBy.id("ru.skoda.service:id/bottom_home");
    // Кнопка Сервис
    private static final By SERVICE_BUTTON = AppiumBy.id("ru.skoda.service:id/bottom_service");
    // Кнопка O SKODA
    private static final By ABOUT_BUTTON = AppiumBy.id("ru.skoda.service:id/bottom_systemInfo");
    // Карточка Записаться на сервис
    private static final By ENTRY_SERVICE_CARD = AppiumBy.id("ru.skoda.service:id/cardViewOneEntryToTheService");

    public MainScreen(AppiumDriver driver) {
        super(driver);
    }

    @Step("Тап на кнопку Сервис")
    public void clickServiceButton() {
        log.info("Нажатие на кнопку 'Сервис'");
        waitClickable(SERVICE_BUTTON).click();
    }

    @Step("Тап на кнопку Главная")
    public void clickMainButton() {
        log.info("Нажатие на кнопку 'Главная'");
        waitClickable(MAIN_HOME_BUTTON).click();
    }

    @Step("Тап на кнопку О SKODA")
    public void clickAboutButton() {
        log.info("Нажатие на кнопку 'О SKODA'");
        waitClickable(ABOUT_BUTTON).click();
    }

    @Step("Проверка отображения карточки Записаться на сервис")
    public boolean isEntryServiceCardVisible() {
        boolean visible = isVisible(ENTRY_SERVICE_CARD);
        log.info("Карточка 'Записаться на сервис' отображается: {}", visible);
        return visible;
    }
}
