package app.opendroiddash.sound;

/** Klangkurve durch fünf Regler. Gezeichnet und eingestellt wird dieselbe Kurve, egal wie viele Bänder das Gerät hat. */
final class Curve {
    static final int[] HERTZ = {60, 230, 910, 3600, 14000};
    static final int COUNT = HERTZ.length;
    /** Mehr kratzt auf Autolautsprechern nur. */
    static final int MAX_DB = 12;

    private Curve() {
    }

    /** Platz einer Frequenz zwischen den Reglern: 0 beim ersten, 4 beim letzten. */
    static float position(float hertz) {
        if (hertz <= HERTZ[0]) {
            return 0;
        }
        for (int i = 1; i < COUNT; i++) {
            if (hertz <= HERTZ[i]) {
                return i - 1 + (float) (Math.log(hertz / HERTZ[i - 1]) / Math.log(HERTZ[i] / (double) HERTZ[i - 1]));
            }
        }
        return COUNT - 1;
    }

    /** Pegel in dB an einem Platz. Die Kurve schwingt zwischen den Reglern nicht über. */
    static float at(float[] gains, float position) {
        if (position <= 0) {
            return gains[0];
        }
        if (position >= COUNT - 1) {
            return gains[COUNT - 1];
        }
        int left = (int) position;
        float t = position - left;
        float from = gains[left];
        float to = gains[left + 1];
        float square = t * t;
        float cube = square * t;
        return (2 * cube - 3 * square + 1) * from + (cube - 2 * square + t) * slope(gains, left)
                + (3 * square - 2 * cube) * to + (cube - square) * slope(gains, left + 1);
    }

    private static float slope(float[] gains, int index) {
        if (index == 0 || index == COUNT - 1) {
            return 0;
        }
        float before = gains[index] - gains[index - 1];
        float after = gains[index + 1] - gains[index];
        return before * after <= 0 ? 0 : 2 * before * after / (before + after);
    }

    /** Ganze dB innerhalb der Grenzen. */
    static float limit(float gain) {
        return Math.round(Math.max(-MAX_DB, Math.min(MAX_DB, gain)));
    }

    static String write(float[] gains) {
        StringBuilder text = new StringBuilder();
        for (float gain : gains) {
            text.append(text.length() == 0 ? "" : ",").append(Math.round(gain));
        }
        return text.toString();
    }

    /** @return neutrale Kurve, wenn der Text fehlt oder beschädigt ist */
    static float[] read(String text) {
        float[] gains = new float[COUNT];
        String[] parts = text == null ? new String[0] : text.split(",");
        if (parts.length == COUNT) {
            try {
                for (int i = 0; i < COUNT; i++) {
                    gains[i] = limit(Integer.parseInt(parts[i].trim()));
                }
            } catch (NumberFormatException e) {
                return new float[COUNT];
            }
        }
        return gains;
    }
}
