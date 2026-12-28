package app.opendroiddash.trips;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Paths;

public class TripRecorderTest {
    private static final long BEGIN = 1_800_000_000_000L;
    /** Ein Hundertstel Grad Breite sind 1113,2 m. */
    private static final double STEP_36_KMH = 10 / 111320.0;

    @Rule
    public TemporaryFolder folder = new TemporaryFolder();

    private double lat = 52;
    private long time = BEGIN;

    private TripFiles files() {
        return new TripFiles(folder.getRoot());
    }

    /** Fährt mit 36 km/h, also 10 m je Sekunde. */
    private void drive(TripRecorder recorder, int seconds) throws IOException {
        for (int i = 0; i < seconds; i++) {
            time += 1000;
            lat += STEP_36_KMH;
            recorder.add(time, lat, 8.5, 36);
        }
    }

    private void stand(TripRecorder recorder, int seconds) throws IOException {
        for (int i = 0; i < seconds; i++) {
            time += 1000;
            recorder.add(time, lat, 8.5, 0);
        }
    }

    @Test
    public void computesDistanceTimesAndSpeeds() throws IOException {
        TripRecorder recorder = new TripRecorder(files());
        stand(recorder, 30);
        assertNull(recorder.trip());
        drive(recorder, 103);
        stand(recorder, 60);
        drive(recorder, 101);
        Trip trip = files().read(files().list().get(0));
        assertEquals(2010, trip.meters, 15);
        assertEquals(261, trip.duration(), 2);
        assertEquals(60, trip.standingSeconds, 1);
        assertEquals(36, trip.maxKmh);
        assertEquals(28, trip.averageKmh());
    }

    @Test
    public void continuesAfterShortStopWithoutPower() throws IOException {
        drive(new TripRecorder(files()), 100);
        long first = files().list().get(0);
        // Der Strom fiel mitten im Schreiben aus.
        try (FileOutputStream out = new FileOutputStream(new File(folder.getRoot(), first + ".fahrt"), true)) {
            out.write(new byte[5]);
        }
        time += 5 * 60 * 1000;
        drive(new TripRecorder(files()), 100);
        assertEquals(1, files().list().size());
        Trip trip = files().read(first);
        assertEquals(1970, trip.meters, 30);
        assertEquals(300, trip.standingSeconds, 5);
        assertEquals(36, trip.maxKmh);
    }

    @Test
    public void startsNewTripAfterLongStop() throws IOException {
        TripRecorder recorder = new TripRecorder(files());
        drive(recorder, 100);
        stand(recorder, 11 * 60);
        assertNull(recorder.trip());
        drive(recorder, 100);
        assertNotNull(recorder.trip());
        assertEquals(2, files().list().size());
    }

    @Test
    public void forgetsManoeuvring() throws IOException {
        TripRecorder recorder = new TripRecorder(files());
        drive(recorder, 10);
        time += 60 * 60 * 1000;
        drive(recorder, 100);
        assertEquals(1, files().list().size());
    }

    @Test
    public void ignoresGpsJump() throws IOException {
        TripRecorder recorder = new TripRecorder(files());
        drive(recorder, 100);
        double before = recorder.trip().meters;
        time += 1000;
        recorder.add(time, lat + 0.1, 8.5, 36);
        assertEquals(before, recorder.trip().meters, 0);
        drive(recorder, 10);
        assertEquals(before + 100, recorder.trip().meters, 15);
    }

    @Test
    public void recoversFromWrongFirstPosition() throws IOException {
        TripRecorder recorder = new TripRecorder(files());
        drive(recorder, 5);
        lat += 3;
        drive(recorder, 113);
        assertEquals(1000, recorder.trip().meters, 15);
        assertEquals(1, files().list().size());
    }

    /** Strecke einer simulierten Fahrt gegen Tempo mal Zeit gerechnet. */
    @Test
    public void matchesSimulatedDrive() throws IOException {
        TripRecorder recorder = new TripRecorder(files());
        double expected = 0;
        for (String line : Files.readAllLines(Paths.get("src/test/resources/fahrten.csv"))) {
            if (line.startsWith("3;")) {
                String[] p = line.split(";");
                time += 1000;
                recorder.add(time, Double.parseDouble(p[1]), Double.parseDouble(p[2]), Integer.parseInt(p[3]));
                expected += Integer.parseInt(p[3]) / 3.6;
            }
        }
        System.out.printf("Fahrt 3: %.0f m aufgezeichnet, %.0f m erwartet%n", recorder.trip().meters, expected);
        assertEquals(expected, recorder.trip().meters, expected * 0.03);
    }
}
