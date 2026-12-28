package app.opendroiddash.street;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.List;
import java.util.Random;

/** Prüft mit der Demo-Karte und 40 Fahrten über deren Straßen, denen GPS-Fehler zugesetzt werden. */
public class StreetFinderTest {
    private final StreetMap map = open();
    /** Anteil richtig angezeigter und falsch angezeigter Limits aus dem letzten {@link #rate}. */
    private double limitRate;
    private double limitWrong;

    private static StreetMap open() {
        try {
            return new StreetMap(ByteBuffer.wrap(Files.readAllBytes(Paths.get("src/main/assets/strassen.bin"))));
        } catch (IOException e) {
            throw new AssertionError(e);
        }
    }

    @Test
    public void usuallyRightDespiteGpsError() throws IOException {
        double good = rate(3);
        double limitGood = limitRate;
        double normal = rate(6);
        double limitNormal = limitRate;
        double poor = rate(10);
        System.out.printf("Richtige Straße bei GPS-Fehler 3 m: %.1f %%, 6 m: %.1f %%, 10 m: %.1f %%%n",
                good * 100, normal * 100, poor * 100);
        System.out.printf("Richtiges Limit: %.1f %%, %.1f %%, %.1f %%; falsches: %.1f %% bei 10 m%n",
                limitGood * 100, limitNormal * 100, limitRate * 100, limitWrong * 100);
        assertTrue(limitGood > 0.9);
        assertTrue(limitNormal > 0.85);
        assertTrue(good > 0.9);
        assertTrue(normal > 0.85);
    }

    /** Anteil der Sekunden mit richtigem Namen. Straßen ohne Namen zählen nicht. */
    private double rate(double errorMeters) throws IOException {
        List<String> lines = Files.readAllLines(Paths.get("src/test/resources/fahrten.csv"), StandardCharsets.UTF_8);
        Random random = new Random(1);
        StreetFinder finder = null;
        String drive = "";
        double x = 0;
        double y = 0;
        int right = 0;
        int all = 0;
        int limits = 0;
        int limitRight = 0;
        int wrong = 0;
        for (int i = 0; i < lines.size(); i++) {
            String[] part = lines.get(i).split(";", 6);
            if (!part[0].equals(drive)) {
                drive = part[0];
                finder = new StreetFinder(map);
            }
            // GPS-Fehler wandert langsam, statt jede Sekunde neu zu springen.
            x = 0.9 * x + Math.sqrt(1 - 0.81) * errorMeters * random.nextGaussian();
            y = 0.9 * y + Math.sqrt(1 - 0.81) * errorMeters * random.nextGaussian();
            StreetInfo info = finder.update(Double.parseDouble(part[1]) + y / 111320,
                    Double.parseDouble(part[2]) + x / 111320, Integer.parseInt(part[3]), i * 1000L, 0);
            if (!part[4].equals("?")) {
                limits++;
                limitRight += info.limit == Integer.parseInt(part[4]) ? 1 : 0;
                wrong += info.limit != Integer.parseInt(part[4]) && info.limit != StreetInfo.UNKNOWN ? 1 : 0;
            }
            if (!part[5].isEmpty()) {
                all++;
                right += info.street.equals(part[5]) ? 1 : 0;
            }
        }
        limitRate = (double) limitRight / limits;
        limitWrong = (double) wrong / limits;
        return (double) right / all;
    }

    @Test
    public void emptyOutsideTheMap() {
        assertEquals("", new StreetFinder(map).update(48.137, 11.575, 50, 0, 0).street);
        assertEquals("", new StreetFinder(map).update(-33.9, 151.2, 50, 0, 0).street);
    }

    @Test
    public void keepsStreetAtStandstillAndForgetsItLater() {
        StreetFinder finder = new StreetFinder(map);
        // Mitten auf der Straße; der erste Punkt der Fahrt liegt auf einer Kreuzung.
        String[] start = line(12);
        double lat = Double.parseDouble(start[1]);
        double lon = Double.parseDouble(start[2]);
        assertEquals(start[5], finder.update(lat, lon, 30, 0, 0).street);
        assertEquals(start[5], finder.update(lat + 0.0005, lon, 0, 1000, 0).street);
        assertEquals(start[5], finder.update(48.137, 11.575, 50, 2000, 0).street);
        assertEquals("", finder.update(48.138, 11.575, 50, 2000 + StreetFinder.KEEP_MS, 0).street);
    }

    @Test
    public void timedLimits() {
        int weekdays = 0b11111;
        assertTrue(StreetMap.applies(weekdays, 7 * 60, 17 * 60, 7 * 60));
        assertFalse(StreetMap.applies(weekdays, 7 * 60, 17 * 60, 17 * 60));
        assertFalse(StreetMap.applies(weekdays, 7 * 60, 17 * 60, 5 * 1440 + 12 * 60));
        // 22 bis 6 Uhr, nur Freitagnacht: gilt auch Samstag früh, nicht Freitag früh.
        int friday = 1 << 4;
        assertTrue(StreetMap.applies(friday, 22 * 60, 6 * 60, 4 * 1440 + 23 * 60));
        assertTrue(StreetMap.applies(friday, 22 * 60, 6 * 60, 5 * 1440 + 5 * 60));
        assertFalse(StreetMap.applies(friday, 22 * 60, 6 * 60, 4 * 1440 + 5 * 60));
        assertFalse(StreetMap.applies(127, 22 * 60, 6 * 60, 12 * 60));
    }

    @Test
    public void limitChangesTogetherWithTheStreet() {
        StreetFinder finder = new StreetFinder(map);
        String[] slow = line(140);
        String[] fast = line(190);
        assertEquals(30, at(finder, slow, 0).limit);
        at(finder, fast, 1000);
        StreetInfo info = at(finder, fast, 2000);
        assertEquals("Nyquist Road", info.street);
        assertEquals(50, info.limit);
    }

    @Test
    public void knowsPlaceNumberAndLimit() {
        StreetInfo info = at(new StreetFinder(map), line(190), 0);
        System.out.println(info.street + " | " + info.number + " | " + info.place + " | " + info.limit);
        assertEquals("Nyquist Road", info.street);
        assertTrue(info.place.startsWith("Null Island"));
    }

    @Test
    public void demoMapKnowsItsArea() {
        assertTrue(map.isDemo());
        double[] area = map.area();
        assertEquals(0.108, area[0], 0.02);
        assertEquals(0.108, area[1], 0.02);
        assertTrue(area[2] > 10_000 && area[2] < 25_000);
    }

    private static StreetInfo at(StreetFinder finder, String[] point, long time) {
        return finder.update(Double.parseDouble(point[1]), Double.parseDouble(point[2]), 30, time, 0);
    }

    private static String[] line(int index) {
        try {
            return Files.readAllLines(Paths.get("src/test/resources/fahrten.csv"), StandardCharsets.UTF_8)
                    .get(index).split(";", 6);
        } catch (IOException e) {
            throw new AssertionError(e);
        }
    }
}
