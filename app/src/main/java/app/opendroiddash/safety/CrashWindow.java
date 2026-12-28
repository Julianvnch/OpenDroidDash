package app.opendroiddash.safety;

/** Zählt Abstürze in einem Zeitfenster. Zustand ist eine kommagetrennte Liste von Zeitstempeln. */
final class CrashWindow {
    static final int LIMIT = 3;
    static final long WINDOW_MS = 2 * 60 * 1000;

    private CrashWindow() {
    }

    /** Fügt einen Absturz hinzu und verwirft Einträge außerhalb des Fensters. */
    static String add(String history, long now) {
        StringBuilder kept = new StringBuilder();
        for (String entry : history.split(",")) {
            // abs: Autoradios stellen ihre Uhr nach dem Start oft sprunghaft um.
            if (!entry.isEmpty() && Math.abs(now - Long.parseLong(entry)) <= WINDOW_MS) {
                kept.append(entry).append(',');
            }
        }
        return kept.append(now).toString();
    }

    static boolean limitReached(String history) {
        return history.split(",").length >= LIMIT;
    }
}
