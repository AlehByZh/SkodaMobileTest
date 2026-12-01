package org.example.screens;

import io.appium.java_client.AppiumDriver;
import io.appium.java_client.pagefactory.AppiumFieldDecorator;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.support.PageFactory;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.WebDriverWait;

import java.time.Duration;

/**
 * Базовый экран: общее ожидание, инициализация PageFactory и явные ожидания элементов.
 * Неявных ожиданий нет намеренно — иначе они складываются с явными и таймауты становятся непредсказуемыми.
 */
public abstract class BaseScreen {

    protected static final Duration TIMEOUT = Duration.ofSeconds(10);

    protected final AppiumDriver driver;

    protected BaseScreen(AppiumDriver driver) {
        this.driver = driver;
        PageFactory.initElements(new AppiumFieldDecorator(driver, Duration.ZERO), this);
    }

    /**
     * Ждёт появления элемента на экране и возвращает его.
     */
    protected WebElement waitVisible(WebElement element) {
        return new WebDriverWait(driver, TIMEOUT).until(ExpectedConditions.visibilityOf(element));
    }

    /**
     * Ждёт, пока элемент станет доступен для нажатия, и возвращает его.
     */
    protected WebElement waitClickable(WebElement element) {
        return new WebDriverWait(driver, TIMEOUT).until(ExpectedConditions.elementToBeClickable(element));
    }
}
