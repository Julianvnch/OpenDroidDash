package app.opendroiddash.radio;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class FrequencyTest {
    @Test
    public void schrittLaeuftAmBandendeUm() {
        assertEquals(98400, Frequency.step(98300, true));
        assertEquals(98200, Frequency.step(98300, false));
        assertEquals(87500, Frequency.step(108000, true));
        assertEquals(108000, Frequency.step(87500, false));
    }

    @Test
    public void anzeigeMitKomma() {
        assertEquals("98,3", Frequency.text(98300));
        assertEquals("100,0", Frequency.text(100000));
        assertEquals("98,35", Frequency.text(98350));
    }

    @Test
    public void mittelwelleIstKeinUkw() {
        assertFalse(Frequency.isFm(531));
        assertTrue(Frequency.isFm(87500));
        assertTrue(Frequency.isFm(108000));
    }
}
