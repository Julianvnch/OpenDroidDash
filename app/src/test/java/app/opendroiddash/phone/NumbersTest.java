package app.opendroiddash.phone;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Arrays;
import java.util.Calendar;
import java.util.List;

public class NumbersTest {
    @Test
    public void erkenntNummernMitUndOhneLandesvorwahl() {
        assertTrue(Numbers.same("+49 171 2345678", "0171 2345678"));
        assertFalse(Numbers.same("0171 2345678", "0171 2345679"));
        assertTrue(Numbers.same("112", "112"));
        assertFalse(Numbers.same("*100#", "#"));
    }

    @Test
    public void bildetAnfangsbuchstaben() {
        assertEquals("JM", Numbers.initials("Julia Maria Meier"));
        assertEquals("Ö", Numbers.initials("öffi"));
        assertEquals("", Numbers.initials("+49 171"));
        assertEquals("", Numbers.initials(""));
        assertEquals("A", Numbers.initials("Anna 2"));
    }

    @Test
    public void nenntUhrzeitGesternUndDatum() {
        long now = at(2026, Calendar.JANUARY, 1, 9, 0);
        assertEquals("8:05", Numbers.when(at(2026, Calendar.JANUARY, 1, 8, 5), now, "Gestern"));
        assertEquals("Gestern", Numbers.when(at(2025, Calendar.DECEMBER, 31, 23, 59), now, "Gestern"));
        assertEquals("30.12.", Numbers.when(at(2025, Calendar.DECEMBER, 30, 12, 0), now, "Gestern"));
    }

    @Test
    public void fasstGleicheAnrufeZusammen() {
        List<PastCall> calls = PastCall.grouped(Arrays.asList(
                new PastCall(PastCall.Kind.MISSED, "Anna", "0171 2345678", 5, 1),
                new PastCall(PastCall.Kind.MISSED, "Anna", "+491712345678", 4, 1),
                new PastCall(PastCall.Kind.DIALED, "Anna", "0171 2345678", 3, 1)));
        assertEquals(2, calls.size());
        assertEquals(2, calls.get(0).count);
        assertEquals(5, calls.get(0).time);
    }

    @Test
    public void deutetGespraechszustaende() {
        assertEquals(Call.State.ACTIVE, Call.state(0));
        assertEquals(Call.State.DIALING, Call.state(3));
        assertEquals(Call.State.RINGING, Call.state(4));
        assertNull(Call.state(7));
    }

    private static long at(int year, int month, int day, int hour, int minute) {
        Calendar time = Calendar.getInstance();
        time.clear();
        time.set(year, month, day, hour, minute);
        return time.getTimeInMillis();
    }
}
