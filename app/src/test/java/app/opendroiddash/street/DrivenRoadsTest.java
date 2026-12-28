package app.opendroiddash.street;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.File;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

/** Prüft mit der Demo-Karte und den 40 simulierten Fahrten. */
public class DrivenRoadsTest {
    private static final String CITY = "Null Island";
    private static final long DAY = 24L * 60 * 60 * 1000;
    private static final long TIME = 1_800_000_000_000L;

    @Rule
    public TemporaryFolder folder = new TemporaryFolder();

    private final byte[] bytes = read();
    private final StreetMap map = new StreetMap(ByteBuffer.wrap(bytes));

    private static byte[] read() {
        try {
            return Files.readAllBytes(Paths.get("src/main/assets/strassen.bin"));
        } catch (IOException e) {
            throw new AssertionError(e);
        }
    }

    private File file() {
        return new File(folder.getRoot(), "gefahren");
    }

    /** Fährt eine der Fahrten ab. Merkt sich die Straßennamen und gibt die Strecke in Metern zurück. */
    private double drive(DrivenRoads roads, int number, double error, Set<String> streets) throws IOException {
        RoadTrack track = new RoadTrack(map, roads);
        Random random = new Random(number);
        double lastLat = Double.NaN;
        double lastLon = 0;
        double way = 0;
        double offsetX = 0;
        double offsetY = 0;
        List<String> lines = Files.readAllLines(Paths.get("src/test/resources/fahrten.csv"), StandardCharsets.UTF_8);
        for (String line : lines) {
            String[] part = line.split(";", -1);
            if (!part[0].equals(String.valueOf(number))) {
                continue;
            }
            double lat = Double.parseDouble(part[1]);
            double lon = Double.parseDouble(part[2]);
            // GPS-Fehler wandern langsam, statt jede Sekunde zu springen.
            offsetX = offsetX * 0.9 + random.nextGaussian() * error * 0.44;
            offsetY = offsetY * 0.9 + random.nextGaussian() * error * 0.44;
            track.add(lat + offsetY / 111320, lon + offsetX / 111320, TIME);
            streets.add(part[5]);
            if (!Double.isNaN(lastLat)) {
                way += Math.hypot((lat - lastLat) * 111320, (lon - lastLon) * 111320);
            }
            lastLat = lat;
            lastLon = lon;
        }
        return way;
    }

    @Test
    public void lightsUpDrivenRoadsAndNoOthers() throws IOException {
        for (double error : new double[]{0, 3, 6}) {
            double way = 0;
            double lit = 0;
            double wrong = 0;
            for (int i = 0; i < 20; i++) {
                File file = new File(folder.getRoot(), "fahrt" + i + "_" + error);
                DrivenRoads roads = new DrivenRoads(map, file, CITY);
                Set<String> streets = new HashSet<>();
                way += drive(roads, i, error, streets);
                lit += roads.allMeters();
                wrong += foreign(file, streets);
            }
            System.out.printf("GPS-Fehler %.0f m: gefahren %.1f km, leuchtet %.1f km, davon falsch %.1f km%n",
                    error, way / 1000, lit / 1000, wrong / 1000);
            assertTrue(lit > way * 0.8 && lit < way * 1.1);
            assertTrue(wrong < lit * (error > 3 ? 0.08 : 0.04));
        }
    }

    /** Länge der gespeicherten Stücke, deren Straße in der Fahrt nicht vorkam. */
    private double foreign(File file, Set<String> streets) throws IOException {
        ByteBuffer data = ByteBuffer.wrap(Files.readAllBytes(file.toPath()));
        data.position(8);
        double meters = 0;
        while (data.hasRemaining()) {
            int bit = data.getInt();
            double lat = data.getInt() / 1e5;
            double lon = data.getInt() / 1e5;
            int length = data.getInt();
            data.getInt();
            String[] name = {null};
            map.visit(lat, lon, 10, segment -> {
                if (map.bit(segment.end) == bit) {
                    name[0] = map.info(segment.line, null, 0).street;
                }
            });
            if (name[0] == null || !streets.contains(name[0])) {
                meters += (length >> 1) / 10.0;
            }
        }
        return meters;
    }

    @Test
    public void countsEachRoadOnceAndSurvivesRestart() throws IOException {
        DrivenRoads roads = new DrivenRoads(map, file(), CITY);
        assertTrue(roads.isEmpty());
        drive(roads, 3, 0, new HashSet<>());
        double once = roads.allMeters();
        drive(roads, 3, 0, new HashSet<>());
        assertEquals(once, roads.allMeters(), 0.01);
        assertTrue(roads.cityMeters() > 0 && roads.cityMeters() <= once + 0.01);

        // Zündung aus mitten im Schreiben
        try (RandomAccessFile cut = new RandomAccessFile(file(), "rw")) {
            cut.setLength(cut.length() + 7);
        }
        DrivenRoads again = new DrivenRoads(map, file(), CITY);
        assertEquals(once, again.allMeters(), 0.01);
        assertEquals(roads.cityMeters(), again.cityMeters(), 0.01);
        assertEquals(once, again.newMeters(TIME - DAY, TIME + DAY), 0.01);
        assertEquals(0, again.newMeters(TIME + DAY, TIME + 2 * DAY), 0);
    }

    @Test
    public void movesToNewerMap() throws IOException {
        DrivenRoads roads = new DrivenRoads(map, file(), CITY);
        drive(roads, 5, 0, new HashSet<>());
        byte[] newer = bytes.clone();
        ByteBuffer.wrap(newer).putInt(4, 20990101);
        StreetMap newMap = new StreetMap(ByteBuffer.wrap(newer));
        DrivenRoads moved = new DrivenRoads(newMap, file(), CITY);
        assertEquals(roads.allMeters(), moved.allMeters(), roads.allMeters() * 0.02);
        assertEquals(moved.allMeters(), new DrivenRoads(newMap, file(), CITY).allMeters(), 0.01);
        assertFalse(new File(file().getPath() + ".alt").exists());
    }

    @Test
    public void startsAgainAfterBrokenFile() throws IOException {
        Files.write(file().toPath(), new byte[100]);
        DrivenRoads roads = new DrivenRoads(map, file(), CITY);
        assertTrue(roads.isEmpty());
        drive(roads, 3, 0, new HashSet<>());
        assertEquals(roads.allMeters(), new DrivenRoads(map, file(), CITY).allMeters(), 0.01);
    }

    @Test
    public void knowsLengthOfCity() {
        double city = map.metersIn(CITY) / 1000;
        double all = map.metersIn("") / 1000;
        System.out.printf("Straßen in der Stadt: %.0f km, auf der ganzen Karte: %.0f km%n", city, all);
        assertTrue(city > 50 && city < all);
        assertEquals(0, map.metersIn("Atlantis"), 0);
    }
}
