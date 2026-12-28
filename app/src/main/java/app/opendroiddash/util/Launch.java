package app.opendroiddash.util;

import android.content.ActivityNotFoundException;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.provider.Settings;
import android.widget.Toast;

import app.opendroiddash.R;

/** Startet fremde Activities. Firmware-Lücken führen zu einem Hinweis statt zu einem Absturz. */
public final class Launch {
    private Launch() {
    }

    public static boolean tryStart(Context context, Intent intent) {
        try {
            context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            return true;
        } catch (ActivityNotFoundException | SecurityException e) {
            return false;
        }
    }

    public static void start(Context context, Intent intent) {
        if (!tryStart(context, intent)) {
            Toast.makeText(context, R.string.cannot_open, Toast.LENGTH_LONG).show();
        }
    }

    public static void app(Context context, ComponentName component) {
        start(context, new Intent(Intent.ACTION_MAIN)
                .addCategory(Intent.CATEGORY_LAUNCHER)
                .setComponent(component)
                .addFlags(Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED));
    }

    public static void systemSettings(Context context) {
        start(context, new Intent(Settings.ACTION_SETTINGS));
    }

    public static void appInfo(Context context, String packageName) {
        start(context, new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.fromParts("package", packageName, null)));
    }
}
