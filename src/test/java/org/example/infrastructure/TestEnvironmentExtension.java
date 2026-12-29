package org.example.infrastructure;

import org.junit.jupiter.api.extension.BeforeAllCallback;
import org.junit.jupiter.api.extension.ExtensionContext;

/**
 * Поднимает эмулятор и Appium один раз на весь прогон JUnit и гасит их при закрытии корневого контекста.
 * Подключается к тестовому классу через {@code @ExtendWith(TestEnvironmentExtension.class)}.
 */
public class TestEnvironmentExtension implements BeforeAllCallback {

    private static final ExtensionContext.Namespace NAMESPACE =
            ExtensionContext.Namespace.create(TestEnvironmentExtension.class);

    @Override
    public void beforeAll(ExtensionContext context) {
        ExtensionContext.Store rootStore = context.getRoot().getStore(NAMESPACE);
        rootStore.computeIfAbsent("test-environment", key -> {
            TestEnvironment.ensureStarted();
            return (AutoCloseable) TestEnvironment::shutdownAfterClass;
        });
    }
}
