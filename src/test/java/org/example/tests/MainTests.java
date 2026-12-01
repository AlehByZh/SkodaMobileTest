package org.example.tests;

import io.appium.java_client.AppiumDriver;
import io.qameta.allure.Epic;
import org.example.extensions.ScreenshotOnFailureExtension;
import org.example.factory.MobileFactory;
import org.example.factory.Platform;
import org.example.infrastructure.TestEnvironmentExtension;
import org.example.screens.AboutScreen;
import org.example.screens.MainScreen;
import org.example.screens.ServiceScreen;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.extension.RegisterExtension;

import static org.junit.jupiter.api.Assertions.assertTrue;

@Epic("Проверка главной страницы приложения")
@ExtendWith(TestEnvironmentExtension.class)
public class MainTests {

    private AppiumDriver driver;

    @RegisterExtension
    ScreenshotOnFailureExtension screenshotOnFailure = new ScreenshotOnFailureExtension(() -> driver);

    private MainScreen main;
    private ServiceScreen service;
    private AboutScreen about;

    @BeforeEach
    public void setUp() {
        driver = MobileFactory.getDriver(Platform.ANDROID);
        main = new MainScreen(driver);
        service = new ServiceScreen(driver);
        about = new AboutScreen(driver);
    }

    @Test
    @DisplayName("Проверка работоспособности кнопки \"Сервис\"")
    public void serviceButtonTest() {
        main.clickServiceButton();
        assertTrue(service.isCalculatorVisible(),
                "На странице \"Сервис\" не отображается карточка \"Калькулятор ТО\"");
    }

    @Test
    @DisplayName("Проверка работоспособности кнопки \"Главная\"")
    public void mainHomeButtonTest() {
        main.clickServiceButton();
        main.clickMainButton();
        assertTrue(main.isEntryServiceCardVisible(),
                "На главной странице не отображается карточка \"Записаться на сервис\"");
    }

    @Test
    @DisplayName("Проверка нажатия карточки \"Юридические условия\" на странице \"O SKODA\"")
    public void checkLawInfoCardTest() {
        main.clickAboutButton();
        about.clickLawInfoCard();
        assertTrue(about.isLawInfoScreenVisible(),
                "Страница \"Юридические условия\" не открылась: заголовок не соответствует ожидаемому");
    }

    @Test
    @DisplayName("Проверка нажатия карточки \"ŠKODA FAMILY\" на странице \"О ŠKODA\"")
    public void checkSkodaFamilyCardTest() {
        main.clickAboutButton();
        about.clickSkodaFamilyCard();
        assertTrue(about.isSkodaFamilyScreenVisible(),
                "Страница \"ŠKODA FAMILY\" не открылась: не отображается изображение страницы");
    }

    @AfterEach
    public void tearDown() {
        if (driver != null) {
            driver.quit();
        }
    }
}
