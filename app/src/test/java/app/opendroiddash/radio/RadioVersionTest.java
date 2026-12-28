package app.opendroiddash.radio;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class RadioVersionTest {
    @Test
    public void bekannteFassungen() {
        assertTrue(RadioVersion.isKnown("V.1.0.2409121625"));
        assertTrue(RadioVersion.isKnown("V.1.0.2509191511"));
        assertTrue(RadioVersion.isKnown("V.1.0.2511061418"));
    }

    @Test
    public void neuereFassungenMitAnderenBefehlen() {
        assertFalse(RadioVersion.isKnown("V.1.0.2512171412"));
        assertFalse(RadioVersion.isKnown("V.1.0.202606171039-mt8163-beta"));
        assertFalse(RadioVersion.isKnown("V.1.0.202609181544-mt8768-beta"));
        assertFalse(RadioVersion.isKnown("V.1.0.202609152111"));
    }

    @Test
    public void unbekannteAngaben() {
        assertFalse(RadioVersion.isKnown(null));
        assertFalse(RadioVersion.isKnown(""));
        assertFalse(RadioVersion.isKnown("1.0"));
        assertFalse(RadioVersion.isKnown("V.2.0.2409121625"));
    }
}
