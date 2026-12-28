package app.opendroiddash.sport;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class SprintTest {
    /** Beschleunigung, die wie beim echten Auto nachlässt. */
    private static double speed(double t, double full) {
        double k = 1.6 / full;
        return t <= 0 ? 0 : Sprint.FULL * (1 - Math.exp(-k * t)) / (1 - Math.exp(-1.6));
    }

    @Test
    public void isAccurateToHalfASecondWhereverGpsFalls() {
        for (double full = 9; full <= 18; full += 1.5) {
            for (int offset = 0; offset < 1000; offset += 50) {
                Sprint sprint = new Sprint();
                for (int i = 0; i < 40 && sprint.state != Sprint.State.DONE; i++) {
                    sprint.add(5000 + i * 1000, (float) speed(i - 4 - offset / 1000.0, full));
                }
                assertEquals(Sprint.State.DONE, sprint.state);
                assertEquals(full, sprint.full, 0.5);
                assertTrue(sprint.half > 0 && sprint.half < sprint.full);
            }
        }
    }

    @Test
    public void acceptsPointsReportedTwice() {
        Sprint sprint = new Sprint();
        for (int i = 0; i < 20; i++) {
            float speed = (float) speed(i - 4.3, 13);
            sprint.add(5000 + i * 1000, speed);
            sprint.add(5030 + i * 1000, speed + 2);
        }
        assertEquals(13, sprint.full, 0.5);
    }

    @Test
    public void needsStandstillFirst() {
        Sprint sprint = new Sprint();
        for (int i = 0; i < 20; i++) {
            sprint.add(i * 1000, 5 + i * 2);
        }
        assertEquals(Sprint.State.WAITING, sprint.state);
    }

    @Test
    public void abortsWhenBrakingAndStartsAgain() {
        Sprint sprint = new Sprint();
        float[] speeds = {0, 0, 2, 5, 8, 11, 14.5f, 15, 11};
        for (int i = 0; i < speeds.length; i++) {
            sprint.add(i * 1000, speeds[i]);
        }
        assertEquals(Sprint.State.ABORTED, sprint.state);
        assertTrue(sprint.half > 0);
        assertEquals(0, sprint.full, 0);
        sprint.add(9000, 5);
        assertEquals(Sprint.State.ABORTED, sprint.state);
        sprint.add(10000, 0);
        assertEquals(Sprint.State.READY, sprint.state);
        sprint.add(11000, 2);
        assertEquals(Sprint.State.RUNNING, sprint.state);
        assertEquals(0, sprint.half, 0);
    }

    @Test
    public void ignoresGapsAndJumps() {
        Sprint gap = new Sprint();
        gap.add(0, 0);
        gap.add(1000, 2);
        gap.add(9000, 28);
        assertEquals(Sprint.State.ABORTED, gap.state);
        assertEquals(0, gap.full, 0);
        Sprint jump = new Sprint();
        jump.add(0, 0);
        jump.add(1000, 30);
        assertEquals(Sprint.State.WAITING, jump.state);
    }

    @Test
    public void countsLaps() {
        LapWatch watch = new LapWatch();
        assertTrue(watch.isEmpty());
        watch.toggle(1000);
        watch.lap(11000);
        watch.lap(18000);
        watch.toggle(20000);
        assertEquals(19000, watch.time(99000));
        watch.toggle(100000);
        watch.lap(101000);
        assertEquals("[10000, 7000, 3000]", watch.laps.toString());
        assertEquals(2, watch.best());
        watch.toggle(101000);
        watch.reset();
        assertTrue(watch.isEmpty());
        assertEquals("9,4", DialView.text(9449));
        assertEquals("1:03,0", DialView.text(63000));
    }
}
