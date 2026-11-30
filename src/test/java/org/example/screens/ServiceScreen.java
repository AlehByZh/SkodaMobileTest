package org.example.screens;

import io.appium.java_client.AppiumDriver;
import io.appium.java_client.pagefactory.AndroidFindBy;
import io.qameta.allure.Step;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.support.FindBy;

public class ServiceScreen extends BaseScreen {

    public ServiceScreen(AppiumDriver driver) {
        super(driver);
    }

    //Карточка Калькулятор ТО
    @FindBy(id = "ru.skoda.service:id/cardViewTwoCalculatorTS")
    private WebElement serviceCalculatorCard;
    //Карточка Казовной ремонт
    @FindBy(id = "ru.skoda.service:id/cardViewFourBodyRepair")
    private WebElement bodyRepairCard;
    //Кнопка Руководства по эксплуатации
    @AndroidFindBy(uiAutomator = "new UiScrollable(new UiSelector().className(\"android.widget.ScrollView\")).scrollIntoView(new UiSelector().resourceId(\"ru.skoda.service:id/layoutCarManuals\"))")
    private WebElement manualsButton;
    //Кнопка Гарантия на авто
    @AndroidFindBy(uiAutomator = "new UiScrollable(new UiSelector().className(\"android.widget.ScrollView\")).scrollIntoView(new UiSelector().resourceId(\"ru.skoda.service:id/layoutWarranty\"))")
    private WebElement warrantyButton;

    @Step("Тап на карточку \"Калькулятор ТО\"")
    public ServiceScreen clickServiceCalculatorCard() {
        waitClickable(serviceCalculatorCard).click();
        return this;
    }

    @Step("Тап на карточку \"Кузовной ремонт\"")
    public ServiceScreen clickBodyRepairCard() {
        waitClickable(bodyRepairCard).click();
        return this;
    }

    @Step("Проверка видимости карточки Калькулятор ТО")
    public boolean isCalculatorVisible() {
        return waitVisible(serviceCalculatorCard).isDisplayed();
    }

    @Step("Тап на кнопку \"Гарантия на авто\"")
    public ServiceScreen clickWarrantyButton() {
        waitClickable(warrantyButton).click();
        return this;
    }
}
