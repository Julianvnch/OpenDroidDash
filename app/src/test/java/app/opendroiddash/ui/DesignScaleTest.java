package app.opendroiddash.ui;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class DesignScaleTest {
    @Test
    public void designSizeIsUnscaled() {
        assertEquals(160, DesignScale.densityFor(1024, 600, 0));
        assertEquals(160, DesignScale.densityFor(600, 1024, 0));
    }

    /** Autoradio mit 1280 × 720 Pixeln und ausgeblendeter Statusleiste. */
    @Test
    public void fillsTheScreenOfTheRadio() {
        assertEquals(200, DesignScale.densityFor(1280, 720, 0));
    }

    /** Dasselbe Radio, falls sich die 60 Pixel hohe Leiste nicht ausblenden lässt. */
    @Test
    public void tallStatusBarShrinksTheLayout() {
        assertEquals(183, DesignScale.densityFor(1280, 720, 60));
    }

    @Test
    public void scalesByTheTighterSide() {
        assertEquals(125, DesignScale.densityFor(800, 480, 24));
        assertEquals(193, DesignScale.densityFor(1280, 720, 24));
        assertEquals(193, DesignScale.densityFor(1920, 720, 24));
    }
}
