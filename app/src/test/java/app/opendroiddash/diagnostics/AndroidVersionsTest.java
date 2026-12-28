package app.opendroiddash.diagnostics;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class AndroidVersionsTest {
    @Test
    public void mapsApiToRelease() {
        assertEquals("5.0", AndroidVersions.releaseFor(21));
        assertEquals("8.1", AndroidVersions.releaseFor(27));
        assertEquals("12", AndroidVersions.releaseFor(31));
        assertEquals("12", AndroidVersions.releaseFor(32));
        assertEquals("16", AndroidVersions.releaseFor(36));
        assertNull(AndroidVersions.releaseFor(20));
    }

    @Test
    public void acceptsGenuineVersions() {
        assertTrue(AndroidVersions.isPlausible("8.1.0", 27));
        assertTrue(AndroidVersions.isPlausible("12", 31));
        assertTrue(AndroidVersions.isPlausible("99", 99));
    }

    @Test
    public void detectsFakedVersion() {
        assertFalse(AndroidVersions.isPlausible("12", 27));
        assertFalse(AndroidVersions.isPlausible("12.0", 29));
        assertFalse(AndroidVersions.isPlausible("1", 31));
    }
}
