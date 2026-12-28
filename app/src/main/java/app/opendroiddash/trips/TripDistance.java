package app.opendroiddash.trips;

import android.content.Context;

import java.io.IOException;

/** Aufgezeichnete Strecke für andere Seiten. Nicht im UI-Thread verwenden. */
public final class TripDistance {
    private TripDistance() {
    }

    /** Meter aller Fahrten, die nach diesem Zeitpunkt begonnen haben. */
    public static double since(Context context, long time) {
        TripFiles files = TripService.files(context);
        double meters = 0;
        for (long start : files.list()) {
            if (start > time) {
                try {
                    meters += files.read(start).meters;
                } catch (IOException e) {
                    // Unlesbare Fahrt: Die Schätzung wird etwas kleiner.
                }
            }
        }
        return meters;
    }
}
