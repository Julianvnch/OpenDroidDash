package app.opendroiddash.sound;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class CurveTest {
    private static final float[] ROCK = Preset.ROCK.gains();

    @Test
    public void reglerLiegenAufDerKurve() {
        for (int i = 0; i < Curve.COUNT; i++) {
            assertEquals(ROCK[i], Curve.at(ROCK, Curve.position(Curve.HERTZ[i])), 0.001f);
        }
    }

    @Test
    public void ausserhalbGiltDerRand() {
        assertEquals(ROCK[0], Curve.at(ROCK, Curve.position(20)), 0);
        assertEquals(ROCK[4], Curve.at(ROCK, Curve.position(20000)), 0);
    }

    @Test
    public void kurveSchwingtNichtUeber() {
        float[] steil = {12, 12, -12, -12, 12};
        for (float position = 0; position <= 4; position += 0.01f) {
            float gain = Curve.at(steil, position);
            assertTrue(gain <= 12.001f && gain >= -12.001f);
        }
    }

    @Test
    public void speichernUndLesen() {
        float[] gains = {-12, 0, 3, 7, 12};
        assertArrayEquals(gains, Curve.read(Curve.write(gains)), 0);
    }

    @Test
    public void beschaedigterTextWirdNeutral() {
        for (String text : new String[]{null, "", "1,2", "1,2,x,4,5"}) {
            assertArrayEquals(new float[5], Curve.read(text), 0);
        }
        assertEquals(12, Curve.read("99,0,0,0,0")[0], 0);
    }
}
