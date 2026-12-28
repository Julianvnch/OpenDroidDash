package app.opendroiddash.radio;


import app.opendroiddash.util.Words;

/** UKW-Frequenzen in kHz, wie der Radiodienst sie benutzt. */
final class Frequency {
    static final int MIN = 87500;
    static final int MAX = 108000;
    private static final int STEP = 100;

    private Frequency() {
    }

    static boolean isFm(int khz) {
        return khz >= MIN && khz <= MAX;
    }

    /** Ein Schritt nach oben oder unten; am Ende des Bands geht es am anderen weiter. */
    static int step(int khz, boolean up) {
        int next = up ? khz + STEP : khz - STEP;
        return next > MAX ? MIN : next < MIN ? MAX : next;
    }

    /** Auf den nächsten Schritt gerundet und im Band gehalten. */
    static int round(float khz) {
        return Math.max(MIN, Math.min(MAX, Math.round(khz / STEP) * STEP));
    }

    /** 98300 wird zu "98,3", 98350 zu "98,35". */
    static String text(int khz) {
        return Words.format(khz % 100 == 0 ? "%.1f" : "%.2f", khz / 1000.0);
    }
}
