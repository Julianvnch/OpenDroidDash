package app.opendroiddash.street;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.AssetFileDescriptor;
import android.location.Location;
import android.os.SystemClock;
import android.util.Log;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.nio.channels.FileChannel;
import java.util.Calendar;
import java.util.Locale;

import app.opendroiddash.Personal;
import app.opendroiddash.R;

/** Straße und Tempolimit am Standort, ohne Internet. Fehlt die Karte, bleibt alles leer. */
public final class Streets {
    /** So lange darf der letzte Name nach dem letzten GPS-Signal stehen bleiben. */
    public static final long KEEP_MS = StreetFinder.KEEP_MS;

    private static final double NAME_METERS = 80;
    private static final Object DRIVEN_LOCK = new Object();
    private static StreetMap shared;
    private static volatile DrivenRoads driven;

    private final StreetMap map;
    private StreetFinder finder;

    public Streets(Context context) {
        map = open(context);
        reset();
    }

    /** Vergisst die bisherige Fahrt, etwa nach einer Pause. */
    public void reset() {
        finder = map == null ? null : new StreetFinder(map);
    }

    public StreetInfo find(Location location, int kmh) {
        if (finder == null) {
            return StreetInfo.NONE;
        }
        // GPS-Zeit, weil die Uhr des Radios ohne Internet falsch gehen kann.
        Calendar time = Calendar.getInstance();
        time.setTimeInMillis(location.getTime());
        int day = (time.get(Calendar.DAY_OF_WEEK) + 5) % 7; // Montag = 0
        return finder.update(location.getLatitude(), location.getLongitude(), kmh, SystemClock.elapsedRealtime(),
                (day * 24 + time.get(Calendar.HOUR_OF_DAY)) * 60 + time.get(Calendar.MINUTE));
    }

    /** Straße an einem Ort, unabhängig von der Fahrtrichtung, oder {@link StreetInfo#NONE}. */
    public static StreetInfo at(Context context, double latitude, double longitude) {
        StreetMap map = open(context);
        if (map == null) {
            return StreetInfo.NONE;
        }
        double[] nearest = {NAME_METERS};
        int[] line = {-1};
        map.visit(latitude, longitude, NAME_METERS, segment -> {
            if (segment.meters < nearest[0] && map.street(segment.line) != 0) {
                nearest[0] = segment.meters;
                line[0] = segment.line;
            }
        });
        return line[0] < 0 ? StreetInfo.NONE : map.info(line[0], null, 0);
    }

    /** Karte zum Zeichnen oder null. */
    public static StreetMap map(Context context) {
        return open(context);
    }

    /** Gefahrene Straßen oder null ohne Karte. Liest beim ersten Mal die Datei, also nicht im UI-Thread. */
    public static DrivenRoads driven(Context context) {
        StreetMap map = open(context);
        synchronized (DRIVEN_LOCK) {
            if (driven == null && map != null) {
                driven = new DrivenRoads(map, drivenFile(context), city(context, map));
            }
            return driven;
        }
    }

    static File drivenFile(Context context) {
        return new File(context.getFilesDir(), "strassen.gefahren");
    }

    /** Merkt sich die Straßen einer Fahrt; null ohne Karte. Nicht im UI-Thread. */
    public static RoadTrack track(Context context) {
        DrivenRoads roads = driven(context);
        return roads == null ? null : new RoadTrack(open(context), roads);
    }

    /** Länge aller Straßen der eigenen Stadt in Metern. Wird je Karte einmal gerechnet, nicht im UI-Thread. */
    public static double cityMeters(Context context) {
        StreetMap map = open(context);
        if (map == null) {
            return 0;
        }
        SharedPreferences prefs = context.getSharedPreferences("streets", Context.MODE_PRIVATE);
        String city = city(context, map);
        String key = "city" + map.date() + city;
        float meters = prefs.getFloat(key, 0);
        if (meters == 0) {
            meters = (float) map.metersIn(city);
            prefs.edit().clear().putFloat(key, meters).apply();
        }
        return meters;
    }

    /** Eigene Stadt aus personal.xml. Leer: die ganze Karte zählt. Die Demo-Karte kennt keine echten Städte. */
    private static String city(Context context, StreetMap map) {
        return map.isDemo() ? "" : context.getString(R.string.personal_city).trim();
    }

    /** Name dessen, was „Meine Straßen“ zählt. */
    public static String cityName(Context context) {
        StreetMap map = open(context);
        String city = map == null ? "" : city(context, map);
        return !city.isEmpty() ? city : map != null && map.isDemo() ? "Null Island" : context.getString(R.string.roads_whole_map);
    }

    /** Breite und Länge der Mitte und Ausdehnung in Metern für die Übersicht. */
    public static double[] cityArea(Context context, StreetMap map) {
        double[] own = map.isDemo() ? new double[0] : Personal.numbers(context.getString(R.string.personal_city_area));
        return own.length == 3 ? new double[]{own[0], own[1], own[2] * 1000} : map.area();
    }

    /** Herkunft der Karte für die Einstellungen. */
    public static String source(Context context) {
        StreetMap map = open(context);
        return map == null ? "" : map.isDemo() ? context.getString(R.string.map_demo)
                : context.getString(R.string.map_source, date(context));
    }

    /** Wie {@link #source}, für eine Zeile. */
    public static String shortSource(Context context) {
        StreetMap map = open(context);
        return map == null ? "" : map.isDemo() ? context.getString(R.string.map_now_demo)
                : context.getString(R.string.map_now, date(context));
    }

    /** Datenstand als TT.MM.JJJJ. */
    private static String date(Context context) {
        StreetMap map = open(context);
        int date = map == null ? 0 : map.date();
        return String.format(Locale.ROOT, "%02d.%02d.%04d", date % 100, date / 100 % 100, date / 10000);
    }

    /**
     * Eine Karte vom USB-Stick geht der eingebauten vor. Beide werden nur eingeblendet, nicht in den Speicher geladen;
     * die eingebaute liegt dafür unkomprimiert in der APK.
     */
    private static synchronized StreetMap open(Context context) {
        if (shared != null) {
            return shared;
        }
        File own = MapImport.file(context);
        if (own.exists()) {
            try {
                shared = MapImport.read(own);
                return shared;
            } catch (IOException | RuntimeException e) {
                Log.w("OpenDroidDash", "Karte vom USB-Stick nicht lesbar", e);
            }
        }
        try (AssetFileDescriptor file = context.getAssets().openFd("strassen.bin");
                FileInputStream stream = file.createInputStream()) {
            shared = new StreetMap(stream.getChannel().map(FileChannel.MapMode.READ_ONLY,
                    file.getStartOffset(), file.getLength()));
            return shared;
        } catch (IOException | IllegalArgumentException e) {
            Log.w("OpenDroidDash", "Straßenkarte nicht lesbar", e);
            return null;
        }
    }
}
