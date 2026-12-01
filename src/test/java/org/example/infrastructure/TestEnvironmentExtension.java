package org.example.infrastructure;

import org.junit.jupiter.api.extension.AfterAllCallback;
import org.junit.jupiter.api.extension.BeforeAllCallback;
import org.junit.jupiter.api.extension.ExtensionContext;

/**
 * Поднимает эмулятор и Appium перед тестами класса и гасит их после.
 * Подключается к тестовому классу через {@code @ExtendWith(TestEnvironmentExtension.class)}.
 */
public class TestEnvironmentExtension implements BeforeAllCallback, AfterAllCallback {

    @Override
    public void beforeAll(ExtensionContext context) {
        TestEnvironment.ensureStarted();
    }

    @Override
    public void afterAll(ExtensionContext context) {
        TestEnvironment.shutdownAfterClass();
    }
}
