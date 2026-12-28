package app.opendroiddash.library;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Anfangsbuchstaben einer sortierten Liste, zum schnellen Blättern. */
public final class Letters {
    public final String[] names;
    private final int[] starts;

    public Letters(List<String> sorted) {
        List<String> found = new ArrayList<>();
        List<Integer> at = new ArrayList<>();
        for (int i = 0; i < sorted.size(); i++) {
            String letter = of(sorted.get(i));
            if (found.isEmpty() || !found.get(found.size() - 1).equals(letter)) {
                found.add(letter);
                at.add(i);
            }
        }
        names = found.toArray(new String[0]);
        starts = new int[at.size()];
        for (int i = 0; i < starts.length; i++) {
            starts[i] = at.get(i);
        }
    }

    public int start(int section) {
        return starts.length == 0 ? 0 : starts[Math.max(0, Math.min(section, starts.length - 1))];
    }

    public int sectionAt(int position) {
        int section = 0;
        while (section + 1 < starts.length && starts[section + 1] <= position) {
            section++;
        }
        return section;
    }

    /** Umlaute zählen zum Grundbuchstaben, Ziffern und Zeichen zu "#". Andere Schriften bleiben zusammen. */
    private static String of(String text) {
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (Character.isDigit(c)) {
                return "#";
            }
            if (Character.isLetter(c)) {
                String plain = Normalizer.normalize(String.valueOf(c), Normalizer.Form.NFD).substring(0, 1);
                return plain.charAt(0) < 0x250 ? plain.toUpperCase(Locale.ROOT) : "…";
            }
        }
        return "#";
    }
}
