package app.opendroiddash.trips;

import java.io.FileOutputStream;
import java.io.IOException;
import java.util.List;

/**
 * Macht aus GPS-Punkten Fahrten. Eine Fahrt beginnt beim Losfahren und endet, wenn der Wagen zehn Minuten
 * steht. Kürzere Pausen, auch mit ausgeschalteter Zündung, gehören dazu. Ohne Android-Abhängigkeit, damit testbar.
 */
final class TripRecorder {
    static final long PAUSE_MS = 10 * 60 * 1000;
    private static final int MAX_TRIPS = 200;
    /** Erst anhaltende Bewegung gilt als Losfahren, nicht ein GPS-Sprung in der Garage. */
    private static final int START_KMH = 7;
    private static final int START_POINTS = 3;
    private static final int MAX_METERS_PER_SECOND = 70;
    /** Liegen so viele Punkte nacheinander woanders, war der bisherige Ort falsch. */
    private static final int MAX_JUMPS = 10;
    /** Alle so viele Punkte wird auf den Speicher geschrieben statt nur in den Puffer von Android. */
    private static final int SYNC_POINTS = 10;

    private final TripFiles files;
    private Trip trip;
    private FileOutputStream out;
    private int moving;
    private int jumps;

    TripRecorder(TripFiles files) {
        this.files = files;
    }

    /** Laufende Fahrt oder null. */
    Trip trip() {
        return trip;
    }

    void add(long time, double latitude, double longitude, int kmh) throws IOException {
        if (trip != null && time - trip.end() > PAUSE_MS) {
            close();
        }
        if (trip == null) {
            moving = kmh < START_KMH ? 0 : moving + 1;
            if (moving < START_POINTS) {
                return;
            }
            open(time, latitude, longitude);
        }
        int second = (int) ((time - trip.start) / 1000);
        int lat = (int) Math.round(latitude * 1e6);
        int lon = (int) Math.round(longitude * 1e6);
        if (trip.size > 0) {
            int last = trip.size - 1;
            int passed = second - trip.seconds[last];
            if (passed <= 0) {
                return;
            }
            if (Trip.distance(trip.lat[last], trip.lon[last], lat, lon) / passed > MAX_METERS_PER_SECOND) {
                if (++jumps >= MAX_JUMPS) {
                    close();
                }
                return;
            }
            jumps = 0;
            if (kmh == 0 && trip.kmh[last] == 0) {
                return;
            }
        }
        trip.add(second, lat, lon, kmh);
        out.write(TripFiles.record(trip, trip.size - 1));
        if (trip.size % SYNC_POINTS == 0 || kmh == 0) {
            out.getFD().sync();
        }
    }

    private void open(long time, double latitude, double longitude) throws IOException {
        List<Long> starts = files.list();
        Trip next = new Trip(time);
        if (!starts.isEmpty()) {
            Trip last = files.read(starts.get(0));
            long pause = time - last.end();
            if (last.size > 0 && pause >= 0 && pause <= PAUSE_MS && isNear(last, latitude, longitude, pause)) {
                next = last;
            } else if (last.meters < Trip.MIN_METERS) {
                files.discard(last.start);
            } else {
                files.log().put(last);
            }
        }
        for (int i = MAX_TRIPS - 1; i < starts.size(); i++) {
            files.discard(starts.get(i));
        }
        out = files.append(next.start);
        trip = next;
    }

    private static boolean isNear(Trip trip, double latitude, double longitude, long pause) {
        int last = trip.size - 1;
        return Trip.distance(trip.lat[last], trip.lon[last], (int) Math.round(latitude * 1e6),
                (int) Math.round(longitude * 1e6)) <= MAX_METERS_PER_SECOND * (pause / 1000.0 + 1);
    }

    void close() {
        moving = 0;
        jumps = 0;
        trip = null;
        if (out != null) {
            try {
                out.close();
            } catch (IOException e) {
                // Alle Punkte sind schon geschrieben.
            }
            out = null;
        }
    }
}
