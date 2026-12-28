package app.opendroiddash.fuel;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class FuelBookTest {
    private static final long DAY = 24 * 3600 * 1000L;

    private static FuelBook book() {
        FuelBook book = new FuelBook();
        book.put(new Refuel(10 * DAY, 80000, 2800, 5000, true));
        book.put(new Refuel(20 * DAY, 80300, 1000, 1800, false));
        book.put(new Refuel(30 * DAY, 80500, 1500, 2700, true));
        book.put(new Refuel(40 * DAY, 81000, 2500, 4500, true));
        return book;
    }

    @Test
    public void verbrauchZwischenVollenTanks() {
        FuelBook book = book();
        assertEquals(0, book.consumption(0), 0);
        assertEquals(0, book.consumption(1), 0);
        assertEquals(5.0, book.consumption(2), 0.001);
        assertEquals(5.0, book.consumption(3), 0.001);
        assertEquals(5.0, book.averageConsumption(), 0.001);
        assertEquals(9.0, book.costPer100(), 0.001);
        assertEquals(0, new FuelBook().averageConsumption(), 0);
    }

    @Test
    public void kostenEinerFahrtNachVerbrauchUndPreisIhrerTankfuellung() {
        FuelBook book = new FuelBook();
        assertEquals(0, book.costPer100At(DAY), 0);
        book.put(new Refuel(10 * DAY, 80000, 3000, 5400, true));  // 1,80 €
        assertEquals(0, book.costPer100At(12 * DAY), 0);
        book.put(new Refuel(20 * DAY, 80500, 2500, 5000, true));  // 5,0 l, 2,00 €
        book.put(new Refuel(30 * DAY, 80800, 2100, 3780, true));  // 7,0 l, 1,80 €
        assertEquals(5.0 * 1.8, book.costPer100At(15 * DAY), 0.001);
        assertEquals(7.0 * 2.0, book.costPer100At(25 * DAY), 0.001);
        // Laufender Tank und Fahrten vor dem ersten Eintrag: Durchschnitt 4600 cl auf 800 km.
        assertEquals(5.75 * 1.8, book.costPer100At(35 * DAY), 0.001);
        assertEquals(5.75 * 1.8, book.costPer100At(5 * DAY), 0.001);
        assertEquals(300, book.kmSince(2));
        assertEquals(0, book.kmSince(0));
    }

    @Test
    public void kilometerstandMussZurReihenfolgePassen() {
        FuelBook book = book();
        assertTrue(book.fits(50 * DAY, 81400, 0));
        assertFalse(book.fits(50 * DAY, 80900, 0));
        assertFalse(book.fits(25 * DAY, 80600, 0));
        assertTrue(book.fits(40 * DAY, 80900, 40 * DAY));
    }

    @Test
    public void speichernLesenAendernLoeschen() {
        FuelBook book = FuelBook.parse(book().format() + "kaputt;1\n");
        assertEquals(book().format(), book.format());
        book.put(new Refuel(40 * DAY, 81000, 3000, 5400, true));
        assertEquals(4, book.entries.size());
        assertEquals(6.0, book.consumption(3), 0.001);
        book.remove(40 * DAY);
        assertEquals(80500, book.last().km);
    }
}
