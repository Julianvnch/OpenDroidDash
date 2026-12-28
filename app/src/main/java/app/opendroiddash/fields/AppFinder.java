package app.opendroiddash.fields;

import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;

import java.util.ArrayList;
import java.util.List;

import app.opendroiddash.apps.AppRepository;

/**
 * Sucht bekannte Funktionen unter den startbaren Apps. Liest die App-Liste einmal beim Erzeugen.
 * Nicht im UI-Thread verwenden.
 */
public final class AppFinder {
    private final List<ResolveInfo> apps;
    private final List<String> labels = new ArrayList<>();

    public AppFinder(Context context) {
        PackageManager pm = context.getPackageManager();
        apps = AppRepository.queryLaunchable(context);
        for (ResolveInfo app : apps) {
            labels.add(app.loadLabel(pm).toString());
        }
    }

    /** Beste passende App oder null. */
    ResolveInfo find(AppMatcher matcher) {
        ResolveInfo best = null;
        int bestScore = AppMatcher.NONE;
        for (int i = 0; i < apps.size(); i++) {
            ResolveInfo app = apps.get(i);
            boolean system =
                    (app.activityInfo.applicationInfo.flags & ApplicationInfo.FLAG_SYSTEM) != 0;
            int score = matcher.score(app.activityInfo.packageName, labels.get(i), system);
            if (score > bestScore) {
                best = app;
                bestScore = score;
            }
        }
        return best;
    }

    public ResolveInfo carPlay() {
        return find(new ZlinkMatcher());
    }

    public ResolveInfo radio() {
        return find(new RadioMatcher());
    }

    /** true, wenn das bekannte ZLINK5-Paket da ist, auch ohne startbares Symbol. */
    public static boolean isZlinkInstalled(Context context) {
        try {
            context.getPackageManager().getPackageInfo(ZlinkMatcher.KNOWN_PACKAGE, 0);
            return true;
        } catch (PackageManager.NameNotFoundException e) {
            return false;
        }
    }
}
