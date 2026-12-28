package app.opendroiddash.diagnostics;

import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.content.pm.ResolveInfo;

import java.util.Set;
import java.util.TreeSet;

import app.opendroiddash.fields.AppFinder;
import app.opendroiddash.home.HomeController;

/**
 * Die Apps des Radioherstellers, auch Dienste ohne Startsymbol, und der ursprüngliche Launcher.
 * Nicht im UI-Thread verwenden.
 */
final class RadioApps {
    /** Aus dem Diagnosebericht des Radios. Der Punkt am Ende trennt com.auto. von com.autochips. */
    private static final String[] PREFIXES = {
            "com.hcn.", "com.auto.", "com.autochips.", "com.zjinnova.", "com.syt."};

    /** Paket der FM-Radio-App oder null. */
    final String radio;
    final String radioLabel;
    final Set<String> packages = new TreeSet<>();

    RadioApps(Context context) {
        ResolveInfo app = new AppFinder(context).radio();
        radio = app == null ? null : app.activityInfo.packageName;
        radioLabel = app == null ? null : app.loadLabel(context.getPackageManager()).toString();
        if (radio != null) {
            packages.add(radio);
        }
        // Er zeigt am Radio Sender und Musik an, kennt also die Schnittstellen dafür.
        for (ResolveInfo launcher : HomeController.otherLaunchers(context)) {
            packages.add(launcher.activityInfo.packageName);
        }
        for (ApplicationInfo info : context.getPackageManager().getInstalledApplications(0)) {
            if (isFromVendor(info.packageName)) {
                packages.add(info.packageName);
            }
        }
    }

    static boolean isFromVendor(String packageName) {
        for (String prefix : PREFIXES) {
            if (packageName.startsWith(prefix)) {
                return true;
            }
        }
        return false;
    }
}
