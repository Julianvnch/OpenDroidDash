package app.opendroiddash.library;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Random;
import java.util.TreeSet;

public class QueueTest {
    @Test
    public void playsInOrderAndEnds() {
        Queue queue = new Queue(3, 1, false, new Random(1));
        assertEquals(1, queue.current());
        assertEquals(2, queue.next(false));
        assertFalse(queue.hasNext());
        assertEquals(Queue.END, queue.next(false));
        assertEquals(2, queue.current());
        assertEquals(1, queue.previous());
    }

    @Test
    public void repeats() {
        Queue queue = new Queue(2, 1, false, new Random(1));
        queue.repeat = Queue.Repeat.ALL;
        assertEquals(0, queue.next(false));
        assertEquals(1, queue.previous());
        queue.repeat = Queue.Repeat.ONE;
        assertEquals(1, queue.next(false));
        assertEquals("Die Taste wechselt trotzdem", 0, queue.next(true));
    }

    @Test
    public void shufflePlaysEverythingOnceStartingWithTheCurrent() {
        for (int seed = 0; seed < 50; seed++) {
            Queue queue = new Queue(20, 7, true, new Random(seed));
            assertEquals(7, queue.current());
            TreeSet<Integer> heard = new TreeSet<>();
            heard.add(queue.current());
            for (int i = 0; i < 19; i++) {
                heard.add(queue.next(false));
            }
            assertEquals(20, heard.size());
            assertEquals(Queue.END, queue.next(false));
        }
    }

    @Test
    public void shuffleCanBeSwitchedWhilePlaying() {
        Queue queue = new Queue(5, 3, true, new Random(4));
        int playing = queue.next(true);
        queue.setShuffle(false);
        assertEquals(playing, queue.current());
        assertTrue(!queue.hasNext() || queue.next(true) == playing + 1);
    }

    @Test
    public void singleSong() {
        Queue queue = new Queue(1, 0, true, new Random(4));
        assertEquals(Queue.END, queue.next(true));
        assertEquals(0, queue.previous());
    }
}
