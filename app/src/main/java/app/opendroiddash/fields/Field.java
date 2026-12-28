package app.opendroiddash.fields;

import android.content.ComponentName;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.ActivityInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Bitmap;

import java.util.EnumMap;
import java.util.Map;

import app.opendroiddash.R;
import app.opendroiddash.apps.AppIcons;
import app.opendroiddash.apps.AppRepository;

/**
 * Belegbares Feld: drei große auf der Startseite, zwei in der Symbolleiste. Gespeichert wird der
 * Name einer {@link Function} oder eine App-Komponente.
 */
public enum Field {
    LARGE(Function.CARPLAY), MIDDLE(Function.RADIO), SMALL(Function.MUSIC),
    NAVIGATION(Function.NAVIGATION), PHONE(Function.PHONE);

    /** Funktionen, deren App OpenDroidDash selbst sucht; ohne Suche ist es eine eigene Seite. */
    public enum Function {
        CARPLAY(R.string.carplay, R.drawable.app_carplay, new ZlinkMatcher()),
        RADIO(R.string.radio, R.drawable.app_radio, new RadioMatcher()),
        MUSIC(R.string.music, R.drawable.app_music, null),
        NAVIGATION(R.string.navigation, R.drawable.app_navigation, NameMatcher.NAVIGATION),
        PHONE(R.string.phone, R.drawable.app_phone, NameMatcher.PHONE),
        TRIPS(R.string.trips, R.drawable.app_trips, null),
        FUEL(R.string.fuel, R.drawable.app_fuel, null),
        SOUND(R.string.equalizer, R.drawable.app_sound, null),
        ROADS(R.string.roads, R.drawable.app_roads, null),
        STOPWATCH(R.string.stopwatch, R.drawable.app_stopwatch, null),
        APPS(R.string.apps, R.drawable.app_apps, null);

        public final int title;
        public final int icon;
        private final AppMatcher matcher;

        Function(int title, int icon, AppMatcher matcher) {
            this.title = title;
            this.icon = icon;
            this.matcher = matcher;
        }
    }

    /** Was das Feld gerade zeigt und startet. */
    public static final class Content {
        public final String title;
        /** Eigenes Symbol oder 0, dann gilt {@link #icon}. */
        public final int iconRes;
        public final Bitmap icon;
        /** Zu startende App; null bei eigenen Seiten oder wenn nichts gefunden wurde. */
        public final ComponentName app;
        /** Belegte Funktion oder null bei einer selbst gewählten App. */
        public final Function function;

        private Content(String title, int iconRes, Bitmap icon,
                ComponentName app, Function function) {
            this.title = title;
            this.iconRes = iconRes;
            this.icon = icon;
            this.app = app;
            this.function = function;
        }

        public boolean isMissing() {
            return app == null && (function == null || function.matcher != null);
        }
    }

    private final Function standard;

    Field(Function standard) {
        this.standard = standard;
    }

    public void save(Context context, String value) {
        prefs(context).edit().putString(name(), value).apply();
    }

    /** Nicht im UI-Thread aufrufen. */
    public static Map<Field, Content> loadAll(Context context, int iconSizePx) {
        AppFinder finder = new AppFinder(context);
        Map<Field, Content> contents = new EnumMap<>(Field.class);
        for (Field field : values()) {
            contents.put(field, field.load(context, finder, iconSizePx));
        }
        return contents;
    }

    private Content load(Context context, AppFinder finder, int iconSizePx) {
        String value = prefs(context).getString(name(), standard.name());
        for (Function function : Function.values()) {
            if (function.name().equals(value)) {
                ResolveInfo app = function.matcher == null ? null : finder.find(function.matcher);
                return new Content(context.getString(function.title),
                        function.icon, null, app == null ? null
                        : AppRepository.componentOf(app), function);
            }
        }
        return customApp(context, ComponentName.unflattenFromString(value), iconSizePx);
    }

    private static Content customApp(Context context, ComponentName component, int iconSizePx) {
        PackageManager pm = context.getPackageManager();
        try {
            if (component == null) {
                throw new PackageManager.NameNotFoundException(); // Unlesbarer Eintrag.
            }
            ActivityInfo info = pm.getActivityInfo(component, 0);
            String label = info.loadLabel(pm).toString();
            return new Content(label, 0,
                    AppIcons.load(context, info, label, iconSizePx), component, null);
        } catch (PackageManager.NameNotFoundException e) {
            // App wurde deinstalliert.
            return new Content(context.getString(R.string.field_empty), R.drawable.app_apps, null,
                    null, null);
        }
    }

    private static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences("assignment", Context.MODE_PRIVATE);
    }
}
