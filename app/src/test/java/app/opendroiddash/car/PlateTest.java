package app.opendroiddash.car;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class PlateTest {
    private static final Plate SAMPLE = Plate.read("AB|CD|12", true);

    @Test
    public void nurErlaubteZeichen() {
        Plate plate = SAMPLE;
        assertEquals("ABE", plate.typed(Plate.CITY, "e").part(Plate.CITY));
        assertEquals("AB", plate.typed(Plate.CITY, "5").part(Plate.CITY));
        assertEquals("CD", plate.typed(Plate.LETTERS, "X").part(Plate.LETTERS));
        assertEquals("12E", plate.typed(Plate.NUMBER, "E").part(Plate.NUMBER));
        assertEquals("12", plate.typed(Plate.NUMBER, "X").part(Plate.NUMBER));
        assertEquals("", plate.with(Plate.NUMBER, "").typed(Plate.NUMBER, "0").part(Plate.NUMBER));
    }

    @Test
    public void speichernUndLesen() {
        Plate plate = SAMPLE.with(Plate.CITY, "GÜ").with(Plate.LETTERS, "").with(Plate.NUMBER, "1234");
        assertEquals(plate, Plate.read(plate.write(), true));
        assertEquals("GÜ 1234", plate.toString());
        assertEquals(Plate.NONE, Plate.read("", true));
        assertEquals(Plate.NONE, Plate.read("kaputt", true));
        assertTrue(Plate.NONE.isEmpty());
        assertTrue(plate.isComplete());
        assertFalse(plate.with(Plate.NUMBER, "").isComplete());
    }

    @Test
    public void andereLaenderMischenBuchstabenUndZiffern() {
        assertEquals("AB12 CDE", Plate.read("AB12|CDE|", false).toString());
        assertEquals("1 ABC 234", Plate.read("1|ABC|234", false).toString());
        assertTrue(Plate.read("AB12|CDE|", true).isEmpty());
        assertTrue(Plate.read("ABCDE||", false).isEmpty());
    }

    @Test
    public void schattenBleibenDunkelUndGlanzWirdHell() {
        int[] red = BodyColor.RED.shades();
        assertEquals(0, red[0]);
        assertTrue((red[158] >> 16 & 0xFF) > 0xA0 && (red[158] & 0xFF) < 0x50);
        assertTrue((red[255] & 0xFF) > 0xD0);
    }
}
