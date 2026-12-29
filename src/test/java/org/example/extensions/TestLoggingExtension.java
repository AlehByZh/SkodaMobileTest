package org.example.extensions;

import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.extension.AfterAllCallback;
import org.junit.jupiter.api.extension.BeforeAllCallback;
import org.junit.jupiter.api.extension.BeforeEachCallback;
import org.junit.jupiter.api.extension.ExtensionContext;
import org.junit.jupiter.api.extension.TestWatcher;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Optional;

/**
 * Логирует запуск, прохождение и завершение тестовых наборов и отдельных тестов.
 */
@NullMarked
public class TestLoggingExtension implements BeforeAllCallback, AfterAllCallback, BeforeEachCallback, TestWatcher {

    private static final Logger LOG = LoggerFactory.getLogger(TestLoggingExtension.class);
    private static final ExtensionContext.Namespace NAMESPACE =
            ExtensionContext.Namespace.create(TestLoggingExtension.class);
    private static final String START_TIME_KEY = "startTimeNanos";

    @Override
    public void beforeAll(ExtensionContext context) {
        LOG.info("=== Запуск тестового набора: {} ===", context.getDisplayName());
    }

    @Override
    public void afterAll(ExtensionContext context) {
        LOG.info("=== Завершение тестового набора: {} ===", context.getDisplayName());
    }

    @Override
    public void beforeEach(ExtensionContext context) {
        context.getStore(NAMESPACE).put(START_TIME_KEY, System.nanoTime());
        LOG.info("--- Старт теста: {} ---", context.getDisplayName());
    }

    @Override
    public void testSuccessful(ExtensionContext context) {
        LOG.info("[PASS] Тест '{}' пройден ({} мс)", context.getDisplayName(), elapsedMillis(context));
    }

    @Override
    public void testFailed(ExtensionContext context, @Nullable Throwable cause) {
        String reason = cause != null ? cause.toString() : "причина не указана";
        LOG.error("[FAIL] Тест '{}' упал ({} мс): {}", context.getDisplayName(), elapsedMillis(context), reason);
    }

    @Override
    public void testAborted(ExtensionContext context, @Nullable Throwable cause) {
        String reason = cause != null ? cause.toString() : "причина не указана";
        LOG.warn("[ABORTED] Тест '{}' прерван ({} мс): {}", context.getDisplayName(), elapsedMillis(context), reason);
    }

    @Override
    public void testDisabled(ExtensionContext context, Optional<String> reason) {
        LOG.info("[SKIP] Тест '{}' пропущен: {}", context.getDisplayName(), reason.orElse("без причины"));
    }

    private static long elapsedMillis(ExtensionContext context) {
        Long startedAt = context.getStore(NAMESPACE).remove(START_TIME_KEY, Long.class);
        if (startedAt == null) {
            return 0L;
        }
        return (System.nanoTime() - startedAt) / 1_000_000L;
    }
}
