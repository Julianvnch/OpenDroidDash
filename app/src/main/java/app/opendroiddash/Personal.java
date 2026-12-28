package app.opendroiddash;

import android.content.Context;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Alles Persönliche aus {@code res/values/personal.xml}: Auto, Kennzeichen, Stadt, Sender, Akzentfarbe. Eigene Werte
 * gehören in {@code personal/res/values/personal.xml}, siehe PERSONALIZE.md. Was am Radio eingestellt wird, hat Vorrang.
 */
public final class Personal {
    private Personal() {
    }

    /** @return eigener Text oder, wenn keiner eingetragen ist, der übersetzte */
    public static String text(Context context, int personal, int standard) {
        String text = context.getString(personal).trim();
        return text.isEmpty() ? context.getString(standard) : text;
    }

    /** Eintrag einer Aufzählung in Kleinbuchstaben; Unbekanntes ergibt die Vorgabe. */
    public static <T extends Enum<T>> T choice(Context context, int personal, T[] all, T standard) {
        return choice(context.getString(personal), all, standard);
    }

    static <T extends Enum<T>> T choice(String text, T[] all, T standard) {
        for (T one : all) {
            if (one.name().toLowerCase(Locale.ROOT).equals(text.trim().toLowerCase(Locale.ROOT))) {
                return one;
            }
        }
        return standard;
    }

    /** Durch | oder Leerzeichen getrennte Zahlen, leer bei einem Tippfehler. */
    public static double[] numbers(String text) {
        List<Double> values = new ArrayList<>();
        for (String part : text.trim().split("[|\\s]+")) {
            try {
                values.add(Double.parseDouble(part));
            } catch (NumberFormatException e) {
                return new double[0];
            }
        }
        double[] numbers = new double[values.size()];
        for (int i = 0; i < numbers.length; i++) {
            numbers[i] = values.get(i);
        }
        return numbers;
    }
}
