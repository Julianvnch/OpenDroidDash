package app.opendroiddash.safety;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Log;

import app.opendroiddash.home.HomeController;

/**
 * Notausgang: Stürzt OpenDroidDash mehrmals kurz hintereinander ab, meldet es sich als Start-Launcher
 * ab. Android fällt dann auf den ursprünglichen Launcher zurück.
 */
public final class CrashGuard {
    private static final String PREFS = "crash";
    private static final String KEY_HISTORY = "history";
    private static final String KEY_LAST = "last";

    private CrashGuard() {
    }

    public static void install(Context context) {
        Thread.UncaughtExceptionHandler system = Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler((thread, error) -> {
            try {
                record(context, error);
            } catch (RuntimeException e) {
                Log.e("CrashGuard", "Absturz konnte nicht protokolliert werden", e);
            } finally {
                if (system != null) {
                    system.uncaughtException(thread, error);
                }
            }
        });
    }

    /** Letzter Absturz als Text oder null. */
    public static String lastCrash(Context context) {
        return prefs(context).getString(KEY_LAST, null);
    }

    private static void record(Context context, Throwable error) {
        String history = CrashWindow.add(
                prefs(context).getString(KEY_HISTORY, ""), System.currentTimeMillis());
        boolean disable = CrashWindow.limitReached(history) && HomeController.isOffered(context);
        // commit statt apply: Der Prozess endet unmittelbar danach.
        prefs(context).edit()
                .putString(KEY_HISTORY, disable ? "" : history)
                .putString(KEY_LAST, Log.getStackTraceString(error))
                .commit();
        if (disable) {
            HomeController.setOffered(context, false);
        }
    }

    private static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }
}
