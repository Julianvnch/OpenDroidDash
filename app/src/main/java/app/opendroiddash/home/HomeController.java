package app.opendroiddash.home;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.os.Build;
import android.provider.Settings;

import java.util.ArrayList;
import java.util.List;

import app.opendroiddash.util.Launch;

/** Schaltet OpenDroidDash als Start-Launcher frei oder ab und findet den ursprünglichen Launcher. */
public final class HomeController {
    private static final String ALIAS = "app.opendroiddash.HomeAlias";

    private HomeController() {
    }

    /** true, wenn Android OpenDroidDash als Start-Launcher zur Auswahl anbietet. */
    public static boolean isOffered(Context context) {
        return context.getPackageManager().getComponentEnabledSetting(alias(context))
                == PackageManager.COMPONENT_ENABLED_STATE_ENABLED;
    }

    public static void setOffered(Context context, boolean offered) {
        context.getPackageManager().setComponentEnabledSetting(alias(context),
                offered ? PackageManager.COMPONENT_ENABLED_STATE_ENABLED
                        : PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                PackageManager.DONT_KILL_APP);
    }

    /** true, wenn die Home-Taste direkt zu OpenDroidDash führt. */
    public static boolean isDefault(Context context) {
        ResolveInfo info = context.getPackageManager()
                .resolveActivity(homeIntent(), PackageManager.MATCH_DEFAULT_ONLY);
        return info != null && context.getPackageName().equals(info.activityInfo.packageName);
    }

    /** Alle anderen installierten Launcher, also normalerweise nur der originale. */
    public static List<ResolveInfo> otherLaunchers(Context context) {
        List<ResolveInfo> result = new ArrayList<>();
        for (ResolveInfo info : context.getPackageManager()
                .queryIntentActivities(homeIntent(), PackageManager.MATCH_DEFAULT_ONLY)) {
            boolean own = context.getPackageName().equals(info.activityInfo.packageName);
            // Androids "FallbackHome" ist nur ein leerer Platzhalter während des Startvorgangs.
            boolean placeholder = info.activityInfo.name.endsWith("FallbackHome");
            if (!own && !placeholder) {
                result.add(info);
            }
        }
        return result;
    }

    public static void open(Context context, ResolveInfo launcher) {
        Launch.start(context, homeIntent().setComponent(new ComponentName(
                launcher.activityInfo.packageName, launcher.activityInfo.name)));
    }

    /**
     * Öffnet die Auswahl des Standard-Launchers. Bis Android 9 erscheint sie direkt beim
     * Home-Aufruf, solange kein Standard gewählt ist. Sonst ist die Systemseite der kürzere Weg.
     */
    public static void openChooser(Context context) {
        ResolveInfo current = context.getPackageManager()
                .resolveActivity(homeIntent(), PackageManager.MATCH_DEFAULT_ONLY);
        boolean undecided = Build.VERSION.SDK_INT < 29 && current != null
                && "android".equals(current.activityInfo.packageName);
        if (undecided || !Launch.tryStart(context, new Intent(Settings.ACTION_HOME_SETTINGS))) {
            goHome(context);
        }
    }

    public static void goHome(Context context) {
        Launch.start(context, homeIntent());
    }

    private static Intent homeIntent() {
        return new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME);
    }

    private static ComponentName alias(Context context) {
        return new ComponentName(context.getPackageName(), ALIAS);
    }
}
