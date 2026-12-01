package org.example.infrastructure;

final class Os {

    private Os() {
    }

    static boolean isWindows() {
        return System.getProperty("os.name", "").toLowerCase().contains("win");
    }
}
