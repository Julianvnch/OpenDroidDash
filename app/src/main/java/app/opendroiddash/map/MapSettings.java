package app.opendroiddash.map;

import android.content.Context;
import android.content.SharedPreferences;

/** Einstellungen der mitfahrenden Karte. */
public final class MapSettings {
    /** So viel Straßennetz ist auf der Startseite neben dem Text zu sehen, in Kilometern. */
    static final double[] AREAS = {1, 1.5, 2, 3, 4, 6};
    private static final int DEFAULT_AREA = 3;
    /** Breite der freien Kartenfläche auf der Startseite. */
    private static final double AREA_DP = 700;
    /** Über Land und auf der Autobahn rückt die Karte weiter weg, sofern gewünscht. */
    private static final double[] TEMPO = {1, 0.75, 0.55};

    private final SharedPreferences prefs;
    private int area;
    public boolean tempo;
    public boolean north;
    /** Hellere Straßen, besser zu sehen bei Sonne. */
    public boolean bright;

    public MapSettings(Context context) {
        prefs = context.getSharedPreferences("map", Context.MODE_PRIVATE);
        area = Math.max(0, Math.min(AREAS.length - 1, prefs.getInt("area", DEFAULT_AREA)));
        tempo = prefs.getBoolean("tempo", true);
        north = prefs.getBoolean("north", false);
        bright = prefs.getBoolean("bright", true);
    }

    public void save() {
        prefs.edit().putInt("area", area).putBoolean("tempo", tempo).putBoolean("north", north)
                .putBoolean("bright", bright).apply();
    }

    public double kilometers() {
        return AREAS[area];
    }

    /** @param step 1 = mehr Umgebung, -1 = näher heran */
    public boolean canStep(int step) {
        return area + step >= 0 && area + step < AREAS.length;
    }

    public void step(int step) {
        if (canStep(step)) {
            area += step;
        }
    }

    /**
     * @param level 0 = Stadt, 1 = Landstraße, 2 = Autobahn
     * @return dp je Meter
     */
    double scale(int level) {
        return scale(AREAS[area], tempo ? level : 0);
    }

    static double scale(double kilometers, int level) {
        return AREA_DP / (kilometers * 1000) * TEMPO[level];
    }
}
