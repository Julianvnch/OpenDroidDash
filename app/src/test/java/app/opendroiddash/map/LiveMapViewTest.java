package app.opendroiddash.map;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class LiveMapViewTest {
    @Test
    public void zoomsWithSpeedAndDoesNotFlicker() {
        assertEquals(0, LiveMapView.zoomFor(50, 0));
        assertEquals(1, LiveMapView.zoomFor(65, 0));
        assertEquals(1, LiveMapView.zoomFor(55, 1));
        assertEquals(0, LiveMapView.zoomFor(45, 1));
        assertEquals(2, LiveMapView.zoomFor(130, 0));
        assertEquals(2, LiveMapView.zoomFor(90, 2));
        assertEquals(0, LiveMapView.zoomFor(30, 2));
    }

    @Test
    public void showsTheChosenArea() {
        assertEquals(700, 3000 * MapSettings.scale(3, 0), 0.01);
        for (int i = 1; i < MapSettings.AREAS.length; i++) {
            assertTrue(MapSettings.scale(MapSettings.AREAS[i], 0) < MapSettings.scale(MapSettings.AREAS[i - 1], 0));
        }
        // Mit Tempo rückt die Karte weiter weg.
        assertTrue(MapSettings.scale(3, 2) < MapSettings.scale(3, 1));
        assertTrue(MapSettings.scale(3, 1) < MapSettings.scale(3, 0));
    }
}
