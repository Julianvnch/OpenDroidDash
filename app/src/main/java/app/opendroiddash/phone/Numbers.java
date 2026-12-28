package app.opendroiddash.phone;

import java.util.Calendar;
import java.util.Locale;

import app.opendroiddash.util.Words;

/** Rechnet und vergleicht Telefonnummern, ohne Android. */
final class Numbers {
    /** So viele Stellen am Ende reichen, um eine Nummer mit und ohne Landesvorwahl wiederzuerkennen. */
    private static final int SIGNIFICANT = 9;

    private Numbers() {
    }

    /** Nur Ziffern, höchstens die letzten neun. */
    static String key(String number) {
        StringBuilder digits = new StringBuilder();
        for (char c : number.toCharArray()) {
            if (c >= '0' && c <= '9') {
                digits.append(c);
            }
        }
        return digits.substring(Math.max(0, digits.length() - SIGNIFICANT));
    }

    static boolean same(String one, String other) {
        String key = key(one);
        return key.isEmpty() ? one.equals(other) : key.equals(key(other));
    }

    /** Anfangsbuchstaben des ersten und letzten Worts, leer bei reinen Nummern. */
    static String initials(String name) {
        String[] words = name.trim().split("[\\s,/-]+");
        String initials = initial(words[0]) + (words.length > 1 ? initial(words[words.length - 1]) : "");
        return initials.toUpperCase(Locale.ROOT);
    }

    private static String initial(String word) {
        if (word.isEmpty() || !Character.isLetter(word.codePointAt(0))) {
            return "";
        }
        return new String(Character.toChars(word.codePointAt(0)));
    }

    /** "14:32", "Gestern" oder "12.03." */
    static String when(long time, long now, String yesterday) {
        Calendar then = Calendar.getInstance();
        then.setTimeInMillis(time);
        Calendar day = Calendar.getInstance();
        day.setTimeInMillis(now);
        if (sameDay(then, day)) {
            return Words.format("%d:%02d", then.get(Calendar.HOUR_OF_DAY), then.get(Calendar.MINUTE));
        }
        day.add(Calendar.DAY_OF_YEAR, -1);
        return sameDay(then, day) ? yesterday : Words.date(Words.dayAndMonth(), time);
    }

    private static boolean sameDay(Calendar one, Calendar other) {
        return one.get(Calendar.YEAR) == other.get(Calendar.YEAR)
                && one.get(Calendar.DAY_OF_YEAR) == other.get(Calendar.DAY_OF_YEAR);
    }
}
