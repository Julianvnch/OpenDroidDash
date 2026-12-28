package app.opendroiddash.safety;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class CrashWindowTest {
    @Test
    public void thirdCrashInWindowReachesLimit() {
        String history = CrashWindow.add("", 1_000);
        assertFalse(CrashWindow.limitReached(history));
        history = CrashWindow.add(history, 2_000);
        assertFalse(CrashWindow.limitReached(history));
        history = CrashWindow.add(history, 3_000);
        assertTrue(CrashWindow.limitReached(history));
    }

    @Test
    public void oldCrashesAreForgotten() {
        String history = CrashWindow.add(CrashWindow.add("", 0), 1_000);
        assertEquals("500000", CrashWindow.add(history, 500_000));
    }

    @Test
    public void clockJumpBackwardsDropsHistory() {
        assertEquals("1000", CrashWindow.add("1700000000000", 1_000));
    }
}
