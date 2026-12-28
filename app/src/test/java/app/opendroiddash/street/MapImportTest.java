package app.opendroiddash.street;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.File;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.Arrays;

/** Prüft, dass nur eine ganze Karte vom USB-Stick übernommen wird. */
public class MapImportTest {
    @Rule
    public TemporaryFolder folder = new TemporaryFolder();

    private static byte[] demo() throws IOException {
        return Files.readAllBytes(Paths.get("src/main/assets/strassen.bin"));
    }

    private static boolean isGood(byte[] bytes) {
        try {
            new StreetMap(ByteBuffer.wrap(bytes)).verify();
            return true;
        } catch (RuntimeException e) {
            return false;
        }
    }

    @Test
    public void acceptsWholeMap() throws IOException {
        assertTrue(isGood(demo()));
    }

    @Test
    public void rejectsPartsAndOtherFiles() throws IOException {
        byte[] demo = demo();
        for (int length : new int[]{0, 3, 39, 40, 500, demo.length / 2, demo.length - 1}) {
            assertFalse("Länge " + length, isGood(Arrays.copyOf(demo, length)));
        }
        assertFalse(isGood(Arrays.copyOf(demo, demo.length + 1)));
        assertFalse(isGood(new byte[100000]));
    }

    /** Eine beschädigte Karte darf durchgehen, aber dann nirgends zum Absturz führen. */
    @Test
    public void acceptedMapsCanBeDrawn() throws IOException {
        byte[] demo = demo();
        int accepted = 0;
        for (int at = 0; at < demo.length; at += 7) {
            byte[] broken = demo.clone();
            broken[at] ^= (byte) 0x90;
            if (!isGood(broken)) {
                continue;
            }
            accepted++;
            StreetMap map = new StreetMap(ByteBuffer.wrap(broken));
            double[] area = map.area();
            try {
                map.visit(area[0], area[1], 3000, segment -> {
                    map.info(segment.line, true, 700);
                    map.toHome(segment);
                });
                map.paint(area[0] - 1, area[1] - 1, area[0] + 1, area[1] + 1, StreetMap.MINOR, new StreetMap.Painter() {
                    @Override
                    public void onLine(int kind) {
                    }

                    @Override
                    public void onPoint(double latitude, double longitude) {
                    }
                });
            } catch (RuntimeException e) {
                fail("Byte " + at + ": " + e);
            }
        }
        assertTrue(accepted > 0);
    }

    @Test
    public void knowsFileNames() {
        assertTrue(MapImport.isMap("strassen.bin"));
        assertTrue(MapImport.isMap("opendroiddash-map.bin"));
        assertTrue(MapImport.isMap("opendroiddash-map-bremen.bin"));
        assertFalse(MapImport.isMap("opendroiddash-map.zip"));
        assertFalse(MapImport.isMap("update.bin"));
    }

    @Test
    public void setsDrivenRoadsAsideOnce() throws IOException {
        File driven = folder.newFile("gefahren");
        Files.write(driven.toPath(), new byte[]{1});
        DrivenRoads.setAside(driven);
        assertFalse(driven.exists());
        Files.write(driven.toPath(), new byte[]{2});
        DrivenRoads.setAside(driven); // Nach einer Unterbrechung bleibt der ältere Stand liegen.
        assertEquals(1, Files.readAllBytes(Paths.get(driven.getPath() + ".alt"))[0]);
    }
}
