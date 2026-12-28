package app.opendroiddash.trips;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.GregorianCalendar;
import java.util.Map;

public class MonthTest {
    @Rule
    public TemporaryFolder folder = new TemporaryFolder();

    private static long at(int year, int month, int day) {
        return new GregorianCalendar(year, month - 1, day, 12, 0).getTimeInMillis();
    }

    private static Trip trip(long start, double meters, int seconds) {
        Trip trip = new Trip(start);
        trip.add(0, 52000000, 8500000, 50);
        trip.add(seconds, 52000000, 8500000, 50);
        trip.meters = meters;
        return trip;
    }

    @Test
    public void sumsUpOneMonth() throws IOException {
        TripLog log = new TripLog(new File(folder.getRoot(), "log"));
        log.put(trip(at(2026, 11, 30), 5000, 600));
        log.put(trip(at(2026, 12, 1), 12000, 900));
        log.put(trip(at(2026, 12, 31), 84200, 4000));
        log.put(trip(at(2026, 12, 31), 84300, 4100));
        log.put(trip(at(2027, 1, 1), 1000, 100));
        Month month = new Month(at(2027, 1, 15), 1);
        month.addAll(log.read());
        assertEquals(2, month.trips);
        assertEquals(96300, month.meters, 0);
        assertEquals(5000, month.seconds);
        assertEquals(84300, month.longestMeters, 0);
        assertEquals(at(2026, 12, 31), month.longestStart);
        log.remove(at(2026, 12, 31));
        Month after = new Month(at(2026, 12, 2), 0);
        after.addAll(log.read());
        assertEquals(1, after.trips);
    }

    @Test
    public void skipsBrokenLines() throws IOException {
        File file = new File(folder.getRoot(), "log");
        Files.write(file.toPath(), "100 200 30\nkaputt\n5 6\n".getBytes("UTF-8"));
        Map<Long, TripLog.Entry> entries = new TripLog(file).read();
        assertEquals(1, entries.size());
        assertEquals(200, entries.get(100L).meters, 0);
    }

    /** Alte Aufzeichnungen verschwinden, im Rückblick zählen sie weiter. */
    @Test
    public void recorderKeepsFinishedTripsInLog() throws IOException {
        TripFiles files = new TripFiles(folder.getRoot());
        TripRecorder recorder = new TripRecorder(files);
        long time = at(2026, 12, 5);
        double lat = 52;
        for (int trip = 0; trip < 2; trip++) {
            for (int i = 0; i < 60; i++) {
                time += 1000;
                lat += 10 / 111320.0;
                recorder.add(time, lat, 8.5, 36);
            }
            time += 2 * TripRecorder.PAUSE_MS;
        }
        assertEquals(1, files.log().read().size());
        long first = files.log().read().keySet().iterator().next();
        files.discard(first);
        assertEquals(1, files.log().read().size());
        files.delete(first);
        assertTrue(files.log().read().isEmpty());
    }
}
