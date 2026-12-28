package app.opendroiddash.ui;

import android.content.Context;
import android.content.res.Configuration;
import android.content.res.Resources;
import android.util.DisplayMetrics;
import android.view.WindowManager;

/**
 * Skaliert die Oberfläche auf den Entwurf mit 1024 × 576: 1 dp im Layout ist 1 Pixel im Entwurf.
 * Die Statusleiste ist ausgeblendet und zählt nur, wenn die Firmware sie trotzdem stehen lässt.
 * Die von Autoradios gemeldete Pixeldichte ist oft falsch und würde das Layout sprengen.
 */
final class DesignScale {
    private static final float WIDTH = 1024;
    private static final float HEIGHT = 576;

    /** true, wenn die Firmware die Statusleiste nicht ausblendet. */
    private static boolean statusBarStays;

    private DesignScale() {
    }

    /** @param barsPx Höhe aller sichtbaren Leisten zusammen */
    static int densityFor(int widthPx, int heightPx, int barsPx) {
        int longSide = Math.max(widthPx, heightPx);
        int shortSide = Math.min(widthPx, heightPx);
        return Math.round(DisplayMetrics.DENSITY_MEDIUM
                * Math.min(longSide / WIDTH, (shortSide - barsPx) / HEIGHT));
    }

    @SuppressWarnings("deprecation") // Der Ersatz existiert erst ab API 30.
    static Configuration configuration(Context context) {
        DisplayMetrics real = realMetrics(context);
        Configuration device = context.getResources().getConfiguration();
        int bars = real.heightPixels - Math.round(device.screenHeightDp * device.densityDpi
                / (float) DisplayMetrics.DENSITY_MEDIUM);
        if (!statusBarStays) {
            bars -= statusBarHeight(); // Android zieht sie auch ausgeblendet ab.
        }
        Configuration override = new Configuration();
        override.fontScale = 1;
        override.densityDpi = densityFor(real.widthPixels, real.heightPixels,
                Math.max(0, Math.min(bars, real.heightPixels / 4)));
        return override;
    }

    /**
     * Merkt sich, wenn der Seite trotz Vollbild die Höhe der Statusleiste fehlt.
     *
     * @return true, wenn die Seite deshalb neu skaliert werden muss
     */
    static boolean statusBarFound(Context context, int pageHeightPx) {
        if (statusBarStays || pageHeightPx <= 0) {
            return false;
        }
        float needed = HEIGHT * context.getResources().getDisplayMetrics().density;
        statusBarStays = pageHeightPx < needed - statusBarHeight() / 2f;
        return statusBarStays;
    }

    private static int statusBarHeight() {
        int id = Resources.getSystem().getIdentifier("status_bar_height", "dimen", "android");
        return id == 0 ? 0 : Resources.getSystem().getDimensionPixelSize(id);
    }

    @SuppressWarnings("deprecation")
    private static DisplayMetrics realMetrics(Context context) {
        DisplayMetrics real = new DisplayMetrics();
        ((WindowManager) context.getSystemService(Context.WINDOW_SERVICE))
                .getDefaultDisplay().getRealMetrics(real);
        return real;
    }
}
