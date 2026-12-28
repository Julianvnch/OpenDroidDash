package app.opendroiddash.car;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Build;
import android.os.PowerManager;
import android.os.Process;
import android.os.SystemClock;
import android.provider.Settings;

/**
 * Entscheidet, wann die Begrüßung läuft: einmal nach dem Einschalten des Radios und nach langem Parken. Nicht bei jeder
 * Rückkehr zur Startseite, auch nicht, wenn Android OpenDroidDash zwischendurch beendet hat.
 */
public final class Greeting {
    private static final String KEY_ON = "greeting";
    private static final String KEY_GREETED = "greeted";
    /** Kürzer dunkel ist nur ein Halt, wie bei den Fahrten. */
    private static final long PARKED_MS = 10 * 60 * 1000;

    /** Seit wann der Bildschirm über der Startseite dunkel ist, oder 0. */
    private static long darkSince;

    private Greeting() {
    }

    static boolean isOn(Context context) {
        return prefs(context).getBoolean(KEY_ON, true);
    }

    /** Nach dem Einschalten zeigt die Startseite die Begrüßung gleich einmal, zum Ansehen. */
    static void setOn(Context context, boolean on) {
        prefs(context).edit().putBoolean(KEY_ON, on).remove(KEY_GREETED).apply();
    }

    /** Beim Verlassen der Startseite aufrufen. */
    public static void left(Context context) {
        PowerManager power = (PowerManager) context.getSystemService(Context.POWER_SERVICE);
        darkSince = power.isInteractive() ? 0 : SystemClock.elapsedRealtime();
    }

    /** @return true höchstens einmal je Start */
    public static boolean isDue(Context context) {
        long dark = darkSince == 0 ? 0 : SystemClock.elapsedRealtime() - darkSince;
        darkSince = 0;
        // Vor Android 7 zählt niemand die Neustarts, dort gilt jeder Start der App.
        int start = Build.VERSION.SDK_INT < 24 ? -Process.myPid()
                : Settings.Global.getInt(context.getContentResolver(), Settings.Global.BOOT_COUNT, 0);
        SharedPreferences prefs = prefs(context);
        boolean due = isOn(context) && isStart(prefs.getInt(KEY_GREETED, Integer.MIN_VALUE), start, dark);
        if (due) {
            prefs.edit().putInt(KEY_GREETED, start).apply();
        }
        return due;
    }

    static boolean isStart(int greeted, int start, long darkMs) {
        return greeted != start || darkMs >= PARKED_MS;
    }

    private static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences("car", Context.MODE_PRIVATE);
    }
}
