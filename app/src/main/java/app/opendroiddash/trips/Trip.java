package app.opendroiddash.trips;

import java.util.Arrays;

/** Eine Fahrt: Messpunkte und die daraus berechneten Werte. Ohne Android-Abhängigkeit, damit testbar. */
final class Trip {
    /** Kürzere Strecken sind Rangieren und keine Fahrt. */
    static final int MIN_METERS = 300;
    /** Größere Abstände zwischen zwei Punkten sind eine Lücke, etwa Tunnel oder ausgeschaltete Zündung. */
    private static final int GAP_SECONDS = 5;
    private static final double METERS_PER_DEGREE = 111320;

    /** Beginn in Millisekunden seit 1970, zugleich Name der Datei. */
    final long start;
    int size;
    /** Sekunden seit Beginn. */
    int[] seconds = new int[512];
    /** Millionstel Grad. */
    int[] lat = new int[512];
    int[] lon = new int[512];
    int[] kmh = new int[512];

    double meters;
    int standingSeconds;
    int maxKmh;

    Trip(long start) {
        this.start = start;
    }

    void add(int second, int latitude, int longitude, int speed) {
        if (size == seconds.length) {
            seconds = Arrays.copyOf(seconds, size * 2);
            lat = Arrays.copyOf(lat, size * 2);
            lon = Arrays.copyOf(lon, size * 2);
            kmh = Arrays.copyOf(kmh, size * 2);
        }
        seconds[size] = second;
        lat[size] = latitude;
        lon[size] = longitude;
        kmh[size] = speed;
        size++;
        if (size > 1) {
            addStep(size - 2, size - 1);
        }
    }

    private void addStep(int from, int to) {
        int time = seconds[to] - seconds[from];
        double way = distance(lat[from], lon[from], lat[to], lon[to]);
        // Im Stand wandert der GPS-Punkt; das ist keine gefahrene Strecke.
        if (kmh[from] == 0 || time > GAP_SECONDS && way / time < 1.5) {
            standingSeconds += time;
        }
        if (kmh[from] > 0 || kmh[to] > 0) {
            meters += way;
        }
        // Ein einzelner Ausreißer zählt nicht als Höchsttempo.
        maxKmh = Math.max(maxKmh, Math.min(kmh[from], kmh[to]));
    }

    int duration() {
        return size == 0 ? 0 : seconds[size - 1];
    }

    long end() {
        return start + duration() * 1000L;
    }

    /** Wie beim Bordcomputer über die ganze Dauer, also mit Standzeit. */
    int averageKmh() {
        return duration() == 0 ? 0 : (int) Math.round(meters / duration() * 3.6);
    }

    /** Meter zwischen zwei Punkten in Millionstel Grad, für kurze Strecken genau genug. */
    static double distance(int latA, int lonA, int latB, int lonB) {
        double y = (latB - latA) / 1e6 * METERS_PER_DEGREE;
        double x = (lonB - lonA) / 1e6 * METERS_PER_DEGREE * Math.cos(Math.toRadians(latA / 1e6));
        return Math.hypot(x, y);
    }
}
