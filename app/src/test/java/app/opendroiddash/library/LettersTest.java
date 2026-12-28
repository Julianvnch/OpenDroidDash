package app.opendroiddash.library;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;

public class LettersTest {
    @Test
    public void groupsSortedNames() {
        Letters letters = new Letters(Arrays.asList("99 Luftballons", "(I Can't Get No)", "Ändern", "Auto",
                "\"Bad\"", "肖邦", "巴赫"));
        assertArrayEquals(new String[]{"#", "I", "A", "B", "…"}, letters.names);
        assertEquals(2, letters.start(2));
        assertEquals(2, letters.sectionAt(3));
        assertEquals(4, letters.sectionAt(6));
        assertEquals("über das Ende hinaus", 5, letters.start(9));
    }

    @Test
    public void emptyList() {
        Letters letters = new Letters(Collections.<String>emptyList());
        assertEquals(0, letters.start(0));
        assertEquals(0, letters.sectionAt(5));
    }
}
