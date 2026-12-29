package org.example.tests;

import io.appium.java_client.AppiumDriver;
import io.appium.java_client.InteractsWithApps;
import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import io.qameta.allure.Severity;
import io.qameta.allure.SeverityLevel;
import org.example.extensions.ScreenshotOnFailureExtension;
import org.example.extensions.TestLoggingExtension;
import org.example.factory.MobileFactory;
import org.example.factory.Platform;
import org.example.infrastructure.TestEnvironmentExtension;
import org.example.screens.AboutScreen;
import org.example.screens.MainScreen;
import org.example.screens.ServiceScreen;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import static org.junit.jupiter.api.Assertions.assertTrue;

@Epic("Проверка главной страницы приложения")
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@ExtendWith({TestEnvironmentExtension.class, TestLoggingExtension.class})
public class MainTests {

    private static final Logger LOG = LoggerFactory.getLogger(MainTests.class);
    private static final String APP_PACKAGE = "ru.skoda.service";

    private AppiumDriver driver;

    @RegisterExtension
    ScreenshotOnFailureExtension screenshotOnFailure = new ScreenshotOnFailureExtension(() -> driver);

    private MainScreen main;
    private ServiceScreen service;
    private AboutScreen about;

    @BeforeAll
    public void setUpDriver() {
        driver = MobileFactory.getDriver(Platform.ANDROID);
        main = new MainScreen(driver);
        service = new ServiceScreen(driver);
        about = new AboutScreen(driver);
    }

    @BeforeEach
    public void restartApp() {
        if (driver instanceof InteractsWithApps apps) {
            apps.terminateApp(APP_PACKAGE);
            apps.activateApp(APP_PACKAGE);
        }
    }

    @Test
    @Feature("Нижняя навигация")
    @Severity(SeverityLevel.CRITICAL)
    @DisplayName("Проверка работоспособности кнопки \"Сервис\"")
    public void serviceButtonTest() {
        main.clickServiceButton();
        assertTrue(service.isCalculatorVisible(),
                "На странице \"Сервис\" не отображается карточка \"Калькулятор ТО\"");
    }

    @Test
    @Feature("Нижняя навигация")
    @Severity(SeverityLevel.CRITICAL)
    @DisplayName("Проверка работоспособности кнопки \"Главная\"")
    public void mainHomeButtonTest() {
        main.clickServiceButton();
        main.clickMainButton();
        assertTrue(main.isEntryServiceCardVisible(),
                "На главной странице не отображается карточка \"Записаться на сервис\"");
    }

    @Test
    @Feature("Экран «О ŠKODA»")
    @Severity(SeverityLevel.NORMAL)
    @DisplayName("Проверка нажатия карточки \"Юридические условия\" на странице \"О ŠKODA\"")
    public void checkLawInfoCardTest() {
        main.clickAboutButton();
        about.clickLawInfoCard();
        assertTrue(about.isLawInfoScreenVisible(),
                "Страница \"Юридические условия\" не открылась: заголовок не соответствует ожидаемому");
    }

    @Test
    @Feature("Экран «О ŠKODA»")
    @Severity(SeverityLevel.NORMAL)
    @DisplayName("Проверка нажатия карточки \"ŠKODA FAMILY\" на странице \"О ŠKODA\"")
    public void checkSkodaFamilyCardTest() {
        main.clickAboutButton();
        about.clickSkodaFamilyCard();
        assertTrue(about.isSkodaFamilyScreenVisible(),
                "Страница \"ŠKODA FAMILY\" не открылась: не отображается изображение страницы");
    }

    @AfterAll
    public void tearDown() {
        if (driver != null) {
            LOG.info("Закрытие сессии драйвера");
            driver.quit();
        }
    }
}
