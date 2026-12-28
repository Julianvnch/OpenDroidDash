package app.opendroiddash.phone;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class FavoritesTest {
    @Test
    public void hinzufuegenSpeichernEntfernen() {
        Favorites favorites = new Favorites();
        assertTrue(favorites.add(new Contact("Anna Becker", "+49 171 2345600")));
        assertTrue(favorites.add(new Contact("Anna", "0171 2345600")));
        assertEquals(1, favorites.contacts.size());
        for (int i = 1; i < Favorites.MAX; i++) {
            assertTrue(favorites.add(new Contact("Nr " + i, "0521123456" + i)));
        }
        assertFalse(favorites.add(new Contact("Zu viel", "0301234567")));
        Favorites read = Favorites.parse(favorites.format() + "kaputt\n");
        assertEquals(Favorites.MAX, read.contacts.size());
        assertEquals("Anna Becker", read.contacts.get(0).name);
        assertEquals("+491712345600", read.contacts.get(0).number);
        read.remove("01712345600");
        assertFalse(read.contains("+491712345600"));
        assertTrue(Favorites.parse("").contacts.isEmpty());
    }

    @Test
    public void vornameGross() {
        assertArrayEquals(new String[]{"Anna", "Becker"}, Favorites.lines("Anna Becker"));
        assertArrayEquals(new String[]{"Mama", ""}, Favorites.lines("Mama"));
    }
}
