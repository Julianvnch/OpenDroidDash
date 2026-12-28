package app.opendroiddash.trips;


import app.opendroiddash.util.Words;

/** Schreibweise von Strecke und Dauer. */
public final class TripTexts {
    private TripTexts() {
    }

    public static String kilometers(double meters) {
        double km = meters / 1000;
        return Words.format(km < 99.95 ? "%.1f km" : "%.0f km", km);
    }

    public static String duration(int seconds) {
        int minutes = Math.round(seconds / 60f);
        return minutes < 60 ? minutes + " min" : Words.format("%d:%02d h", minutes / 60, minutes % 60);
    }
}
