package app.opendroiddash.apps;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;

import java.text.Collator;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Liest die startbaren Anwendungen aus dem PackageManager. Nicht im UI-Thread aufrufen. */
public final class AppRepository {
    private AppRepository() {
    }

    /** Alle Activities mit Launcher-Symbol, ohne OpenDroidDash selbst. */
    public static List<ResolveInfo> queryLaunchable(Context context) {
        Intent intent = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        List<ResolveInfo> result = new ArrayList<>();
        for (ResolveInfo info : context.getPackageManager().queryIntentActivities(intent, 0)) {
            if (!context.getPackageName().equals(info.activityInfo.packageName)) {
                result.add(info);
            }
        }
        return result;
    }

    public static List<AppEntry> load(Context context, int iconSizePx) {
        PackageManager pm = context.getPackageManager();
        List<AppEntry> apps = new ArrayList<>();
        for (ResolveInfo info : queryLaunchable(context)) {
            String label = info.loadLabel(pm).toString();
            apps.add(new AppEntry(label, componentOf(info),
                    AppIcons.load(context, info.activityInfo, label, iconSizePx)));
        }
        Collator collator = Collator.getInstance();
        Collections.sort(apps, (a, b) -> collator.compare(a.label, b.label));
        return apps;
    }

    public static ComponentName componentOf(ResolveInfo info) {
        return new ComponentName(info.activityInfo.packageName, info.activityInfo.name);
    }
}
