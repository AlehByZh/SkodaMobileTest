package org.example.screens;

import io.appium.java_client.AppiumDriver;
import io.appium.java_client.pagefactory.AndroidFindBy;
import io.qameta.allure.Step;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.support.FindBy;

public class AboutScreen extends BaseScreen {

    //Заголовки страниц. Сверяются в коде, а не в UiSelector: text() в локаторе чувствителен к регистру и локали
    private static final String LAW_INFO_TITLE = "ЮРИДИЧЕСКИЕ УСЛОВИЯ";

    public AboutScreen(AppiumDriver driver) {
        super(driver);
    }

    //Карточка Юридические условия
    @AndroidFindBy(uiAutomator = "new UiScrollable(new UiSelector().resourceId(\"ru.skoda.service:id/aboutRecycler\")).setAsHorizontalList().scrollIntoView(new UiSelector().text(\"" + LAW_INFO_TITLE + "\"))")
    private WebElement lawInfoCard;
    //Заголовок открытой страницы (общий toolbar)
    @FindBy(id = "ru.skoda.service:id/toolbarTitle")
    private WebElement toolbarTitle;
    @AndroidFindBy(uiAutomator = "new UiScrollable(new UiSelector().resourceId(\"ru.skoda.service:id/aboutRecycler\")).setAsHorizontalList().scrollIntoView(new UiSelector().text(\"ŠKODA FAMILY\"))")
    private WebElement skodaFamilyCard;
    //Картинка страницы Skoda Family
    @FindBy(id = "ru.skoda.service:id/backgroundImageFamily")
    private WebElement skodaFamilyImage;

    @Step("Тап на карточку \"ЮРИДИЧЕСКИЕ УСЛОВИЯ\"")
    public AboutScreen clickLawInfoCard() {
        waitClickable(lawInfoCard).click();
        return this;
    }

    @Step("Тап на карточку \"ŠKODA FAMILY\"")
    public AboutScreen clickSkodaFamilyCard() {
        waitClickable(skodaFamilyCard).click();
        return this;
    }

    @Step("Проверка открытия страницы \"ŠKODA FAMILY\"")
    public boolean isSkodaFamilyScreenVisible() {
        return waitVisible(skodaFamilyImage).isDisplayed();
    }

    @Step("Проверка открытия страницы \"Юридические условия\"")
    public boolean isLawInfoScreenVisible() {
        return waitVisible(toolbarTitle).getText().trim().equalsIgnoreCase(LAW_INFO_TITLE);
    }
}
