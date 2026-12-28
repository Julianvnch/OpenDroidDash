package app.opendroiddash.speed;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.assertEquals;

import org.junit.Test;

import app.opendroiddash.street.StreetInfo;

public class SpeedLogicTest {
    @Test
    public void convertsAndRounds() {
        assertEquals(50, SpeedLogic.toKmh(13.89f));
        assertEquals(48, SpeedLogic.toKmh(13.4f));
        assertEquals(130, SpeedLogic.toKmh(36.1f));
    }

    @Test
    public void hidesNoiseAtStandstill() {
        assertEquals(0, SpeedLogic.toKmh(0));
        assertEquals(0, SpeedLogic.toKmh(0.5f));
        assertEquals(3, SpeedLogic.toKmh(0.8f));
    }

    @Test
    public void warnsOnlyAboveNineteenTooFast() {
        assertFalse(SpeedLogic.isTooFast(69, 50));
        assertTrue(SpeedLogic.isTooFast(70, 50));
        assertFalse(SpeedLogic.isTooFast(200, StreetInfo.UNLIMITED));
        assertFalse(SpeedLogic.isTooFast(200, StreetInfo.UNKNOWN));
    }
}
