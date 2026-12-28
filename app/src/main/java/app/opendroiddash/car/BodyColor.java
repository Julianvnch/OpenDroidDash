package app.opendroiddash.car;

import app.opendroiddash.R;

/** Wählbare Lackfarben. Silber ist das unveränderte Bild. */
enum BodyColor {
    SILVER(R.string.car_silver, 0xFFB9BEC6),
    WHITE(R.string.car_white, 0xFFF4F5F6),
    GREY(R.string.car_grey, 0xFF5B6067),
    BLACK(R.string.car_black, 0xFF17191D),
    RED(R.string.car_red, 0xFFB5101C),
    BLUE(R.string.car_blue, 0xFF1C4F9C),
    YELLOW(R.string.car_yellow, 0xFFF5C518),
    GREEN(R.string.car_green, 0xFF3D7D46);

    /** So hell ist der silberne Lack des Bilds dort, wo er seine eigentliche Farbe zeigt. */
    private static final float NEUTRAL = 0.62f;

    final int title;
    final int color;

    BodyColor(int title, int color) {
        this.title = title;
        this.color = color;
    }

    /**
     * Zu jeder Helligkeit des Bilds (0 bis 255) der Farbton dieses Lacks. Schatten werden dunkler, Glanzlichter
     * laufen ins Weiße, dunkle Lacke spiegeln etwas mehr.
     */
    int[] shades() {
        int[] shades = new int[256];
        for (int i = 0; i < shades.length; i++) {
            float light = i / 255f;
            shades[i] = channel(color >> 16 & 0xFF, light) << 16 | channel(color >> 8 & 0xFF, light) << 8
                    | channel(color & 0xFF, light);
        }
        return shades;
    }

    private static int channel(int value, float light) {
        float paint = value / 255f;
        float level = light / NEUTRAL;
        float shine = level <= 1 ? 0 : (float) Math.pow((level - 1) / (1 / NEUTRAL - 1), 1.3) * 0.9f;
        float result = paint * Math.min(1, level) + (1 - paint) * (shine + 0.16f * light * light);
        return Math.round(Math.min(1, result) * 255);
    }
}
