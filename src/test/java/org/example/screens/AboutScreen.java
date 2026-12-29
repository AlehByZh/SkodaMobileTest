package org.example.screens;

import io.appium.java_client.AppiumBy;
import io.appium.java_client.AppiumDriver;
import io.appium.java_client.remote.AppiumWebElement;
import io.qameta.allure.Step;
import org.openqa.selenium.By;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.remote.RemoteWebElement;

import java.util.Map;

public class AboutScreen extends BaseScreen {

    // Заголовки страниц. Сверяются в коде, а не в локаторе: text() чувствителен к регистру и локали
    private static final String LAW_INFO_TITLE = "ЮРИДИЧЕСКИЕ УСЛОВИЯ";
    private static final String SKODA_FAMILY_TITLE = "ŠKODA FAMILY";
    private static final int MAX_SCROLL_ATTEMPTS = 5;

    private static final By ABOUT_RECYCLER = AppiumBy.id("ru.skoda.service:id/aboutRecycler");
    // Заголовок открытой страницы (общий toolbar)
    private static final By TOOLBAR_TITLE = AppiumBy.id("ru.skoda.service:id/toolbarTitle");
    // Картинка страницы Skoda Family
    private static final By SKODA_FAMILY_IMAGE = AppiumBy.id("ru.skoda.service:id/backgroundImageFamily");

    public AboutScreen(AppiumDriver driver) {
        super(driver);
    }

    @Step("Тап на карточку \"ЮРИДИЧЕСКИЕ УСЛОВИЯ\"")
    public void clickLawInfoCard() {
        log.info("Переход на карточку '{}'", LAW_INFO_TITLE);
        scrollToCard(LAW_INFO_TITLE).click();
    }

    @Step("Тап на карточку \"ŠKODA FAMILY\"")
    public void clickSkodaFamilyCard() {
        log.info("Переход на карточку '{}'", SKODA_FAMILY_TITLE);
        scrollToCard(SKODA_FAMILY_TITLE).click();
    }

    @Step("Проверка открытия страницы \"ŠKODA FAMILY\"")
    public boolean isSkodaFamilyScreenVisible() {
        boolean visible = isVisible(SKODA_FAMILY_IMAGE);
        log.info("Экран '{}' отображается: {}", SKODA_FAMILY_TITLE, visible);
        return visible;
    }

    @Step("Проверка открытия страницы \"Юридические условия\"")
    public boolean isLawInfoScreenVisible() {
        boolean visible = hasTextIgnoreCase(TOOLBAR_TITLE, LAW_INFO_TITLE);
        log.info("Экран '{}' отображается: {}", LAW_INFO_TITLE, visible);
        return visible;
    }

    private WebElement scrollToCard(String title) {
        By cardLocator = By.xpath(
                "//*[@resource-id='ru.skoda.service:id/aboutRecycler']//*[@text='" + title + "']");
        WebElement recycler = waitVisible(ABOUT_RECYCLER);
        if (isDisplayedNow(cardLocator)) {
            return waitClickable(cardLocator);
        }
        String elementId = switch (recycler) {
            case AppiumWebElement appiumElement -> appiumElement.getId();
            case RemoteWebElement remoteElement -> remoteElement.getId();
            default -> null;
        };
        if (elementId == null) {
            return waitClickable(cardLocator);
        }
        for (int attempt = 0; attempt < MAX_SCROLL_ATTEMPTS; attempt++) {
            Boolean canScrollMore = (Boolean) driver.executeScript("mobile: scrollGesture", Map.of(
                    "elementId", elementId,
                    "direction", "right",
                    "percent", 0.75
            ));
            if (isDisplayedNow(cardLocator)) {
                return waitClickable(cardLocator);
            }
            if (!Boolean.TRUE.equals(canScrollMore)) {
                break;
            }
        }
        return waitClickable(cardLocator);
    }
}
