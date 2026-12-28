package app.opendroiddash.car;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class GreetingTest {
    @Test
    public void nurNachEinschaltenOderLangemParken() {
        assertTrue(Greeting.isStart(Integer.MIN_VALUE, 7, 0));
        assertTrue(Greeting.isStart(6, 7, 0));
        assertFalse(Greeting.isStart(7, 7, 0));
        assertFalse(Greeting.isStart(7, 7, 5 * 60 * 1000));
        assertTrue(Greeting.isStart(7, 7, 8 * 3600 * 1000));
    }
}
