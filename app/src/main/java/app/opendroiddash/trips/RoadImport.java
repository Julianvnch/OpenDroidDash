package app.opendroiddash.trips;

import android.annotation.SuppressLint;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.Process;
import android.util.Log;

import java.io.IOException;
import java.util.List;

import app.opendroiddash.street.RoadTrack;
import app.opendroiddash.street.Streets;

/**
 * Übernimmt einmalig die Fahrten, die vor „Meine Straßen“ aufgezeichnet wurden. Eigener Thread mit niedriger
 * Priorität, damit Aufzeichnung und Bedienung nicht warten.
 */
final class RoadImport {
    private static final String KEY_DONE = "trips_imported";
    /** Beginn der letzten übernommenen Fahrt, damit es nach einer Unterbrechung dort weitergeht. */
    private static final String KEY_LAST = "last_imported";

    private static boolean running;

    private RoadImport() {
    }

    @SuppressLint("ApplySharedPref") // Beim Start der App, bevor sonst etwas läuft.
    static void again(Context context, long since) {
        context.getSharedPreferences("roads", Context.MODE_PRIVATE).edit()
                .putBoolean(KEY_DONE, false).putLong(KEY_LAST, since - 1).commit();
    }

    static synchronized void start(Context context) {
        SharedPreferences prefs = context.getSharedPreferences("roads", Context.MODE_PRIVATE);
        if (!running && !prefs.getBoolean(KEY_DONE, false)) {
            running = true;
            new Thread(() -> run(context, prefs), "strassen").start();
        }
    }

    private static void run(Context context, SharedPreferences prefs) {
        Process.setThreadPriority(Process.THREAD_PRIORITY_LOWEST);
        RoadTrack track = Streets.track(context);
        TripFiles files = TripService.files(context);
        List<Long> starts = files.list();
        for (int i = starts.size() - 1; i >= 0; i--) {
            long start = starts.get(i);
            if (start <= prefs.getLong(KEY_LAST, 0)) {
                continue;
            }
            try {
                Trip trip = files.read(start);
                if (trip.meters >= Trip.MIN_METERS && track != null) {
                    track.reset();
                    for (int k = 0; k < trip.size; k++) {
                        track.add(trip.lat[k] / 1e6, trip.lon[k] / 1e6, start);
                    }
                }
                if (trip.meters >= Trip.MIN_METERS && i > 0) {
                    files.log().put(trip);
                }
            } catch (IOException e) {
                Log.w("OpenDroidDash", "Fahrt nicht übernommen", e);
            }
            prefs.edit().putLong(KEY_LAST, start).apply();
        }
        prefs.edit().putBoolean(KEY_DONE, true).apply();
        running = false;
    }
}
