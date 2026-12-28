package app.opendroiddash.radio;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Gespeicherte Sender in der Reihenfolge des Nutzers. Beim ersten Mal die aus personal.xml. */
final class Stations {
    /** So viele passen als große Tasten in die Liste. */
    static final int MAX = 8;
    private static final String KEY = "order";

    private Stations() {
    }

    static List<Station> load(Context context) {
        String saved = prefs(context).getString(KEY, null);
        return saved == null ? standard() : parse(saved);
    }

    /** Ersetzt einen Sender auf derselben Frequenz, ein neuer kommt ans Ende. */
    static void put(Context context, Station station) {
        List<Station> list = load(context);
        int index = list.indexOf(at(list, station.khz));
        if (index >= 0) {
            list.set(index, station);
        } else {
            list.add(station);
        }
        save(context, list);
    }

    static void move(Context context, int from, int to) {
        List<Station> list = load(context);
        list.add(to, list.remove(from));
        save(context, list);
    }

    static void remove(Context context, int khz) {
        List<Station> list = load(context);
        list.remove(at(list, khz));
        save(context, list);
    }

    private static void save(Context context, List<Station> list) {
        prefs(context).edit().putString(KEY, format(list)).apply();
    }

    static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences("radio", Context.MODE_PRIVATE);
    }

    static List<Station> standard() {
        List<Station> list = new ArrayList<>();
        for (Logo logo : Logo.all()) {
            if (list.size() < MAX) {
                list.add(new Station(logo.frequencies[0], logo.title));
            }
        }
        return list;
    }

    static String format(List<Station> list) {
        StringBuilder text = new StringBuilder();
        for (Station station : list) {
            text.append(station.write()).append('\n');
        }
        return text.toString();
    }

    static List<Station> parse(String text) {
        List<Station> list = new ArrayList<>();
        for (String line : text.split("\n")) {
            Station station = Station.read(line);
            if (station != null) {
                list.add(station);
            }
        }
        return list;
    }

    static List<Station> byFrequency(List<Station> list) {
        List<Station> sorted = new ArrayList<>(list);
        Collections.sort(sorted, (a, b) -> Integer.compare(a.khz, b.khz));
        return sorted;
    }

    /** @return null, wenn die Frequenz nicht gespeichert ist */
    static Station at(List<Station> list, int khz) {
        for (Station station : list) {
            if (station.khz == khz) {
                return station;
            }
        }
        return null;
    }

    /** Die gespeicherten Sender und, falls nötig, der gerade eingestellte. */
    static List<Station> including(List<Station> list, int khz) {
        List<Station> all = new ArrayList<>(list);
        if (Frequency.isFm(khz) && at(list, khz) == null) {
            all.add(Station.suggested(khz));
        }
        return all;
    }

    /**
     * Nächster Sender in der eigenen Reihenfolge, am Ende wieder von vorn. Ein nicht gespeicherter zählt
     * als letzter. null, wenn es keinen anderen gibt.
     */
    static Station next(List<Station> list, int khz, boolean up) {
        int count = list.size();
        if (count == 0) {
            return null;
        }
        int index = list.indexOf(at(list, khz));
        int next = index < 0 ? up ? 0 : count - 1 : (index + (up ? 1 : count - 1)) % count;
        return next == index ? null : list.get(next);
    }
}
