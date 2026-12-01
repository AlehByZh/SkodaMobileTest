package org.example.infrastructure;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/**
 * Последние строки лога — чтобы ошибка старта Appium/эмулятора сразу показывала причину в отчёте теста.
 */
final class LogTail {

    private static final int MAX_LINES = 40;

    private LogTail() {
    }

    static String of(Path file) {
        try {
            List<String> lines = Files.readAllLines(file, StandardCharsets.UTF_8);
            int from = Math.max(0, lines.size() - MAX_LINES);
            return "--- последние строки " + file + " ---" + System.lineSeparator()
                    + String.join(System.lineSeparator(), lines.subList(from, lines.size()));
        } catch (IOException e) {
            return "(лог " + file + " недоступен: " + e.getMessage() + ")";
        }
    }
}
