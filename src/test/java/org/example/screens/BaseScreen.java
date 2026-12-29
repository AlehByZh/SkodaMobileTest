package org.example.screens;

import io.appium.java_client.AppiumDriver;
import org.openqa.selenium.By;
import org.openqa.selenium.NoSuchElementException;
import org.openqa.selenium.StaleElementReferenceException;
import org.openqa.selenium.TimeoutException;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.WebDriverWait;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Duration;

/**
 * Базовый экран: общее ожидание и явные ожидания элементов по локаторам {@link By}.
 * Неявных ожиданий нет намеренно — иначе они складываются с явными и таймауты становятся непредсказуемыми.
 */
public abstract class BaseScreen {

    protected static final Duration TIMEOUT = Duration.ofSeconds(10);

    protected final Logger log = LoggerFactory.getLogger(getClass());
    protected final AppiumDriver driver;

    protected BaseScreen(AppiumDriver driver) {
        this.driver = driver;
    }

    private WebDriverWait newWait() {
        return (WebDriverWait) new WebDriverWait(driver, TIMEOUT)
                .ignoring(StaleElementReferenceException.class);
    }

    /**
     * Ждёт появления элемента на экране и возвращает его.
     */
    protected WebElement waitVisible(By locator) {
        return newWait().until(ExpectedConditions.visibilityOfElementLocated(locator));
    }

    /**
     * Ждёт, пока элемент станет доступен для нажатия, и возвращает его.
     */
    protected WebElement waitClickable(By locator) {
        return newWait().until(ExpectedConditions.elementToBeClickable(locator));
    }

    /**
     * Проверяет, появился ли элемент на экране в пределах таймаута.
     * Не бросает {@link TimeoutException}, {@link NoSuchElementException} или {@link StaleElementReferenceException},
     * чтобы в тесте срабатывало сообщение {@code assertTrue}.
     */
    protected boolean isVisible(By locator) {
        try {
            return waitVisible(locator).isDisplayed();
        } catch (TimeoutException | NoSuchElementException | StaleElementReferenceException e) {
            return false;
        }
    }

    /**
     * Мгновенно проверяет, отображается ли элемент прямо сейчас, без ожидания {@link #TIMEOUT}.
     */
    protected boolean isDisplayedNow(By locator) {
        try {
            return driver.findElements(locator).stream().anyMatch(WebElement::isDisplayed);
        } catch (StaleElementReferenceException e) {
            return false;
        }
    }

    /**
     * Проверяет, что видимый элемент содержит ожидаемый текст без учёта регистра и крайних пробелов.
     */
    protected boolean hasTextIgnoreCase(By locator, String expectedText) {
        try {
            return waitVisible(locator).getText().trim().equalsIgnoreCase(expectedText);
        } catch (TimeoutException | NoSuchElementException | StaleElementReferenceException e) {
            return false;
        }
    }
}
