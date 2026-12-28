package app.opendroiddash.car;

import java.util.Locale;

/**
 * Kennzeichen aus drei Teilen, in Deutschland Ort, Buchstaben und Zahl. In anderen Ländern darf jeder Teil Buchstaben und
 * Ziffern mischen. Unveränderlich, ohne Android-Abhängigkeit.
 */
final class Plate {
    /** Kein eigenes Kennzeichen: Auf dem Schild steht der Name der App. */
    static final Plate NONE = new Plate(true, "", "", "");
    static final int CITY = 0;
    static final int LETTERS = 1;
    static final int NUMBER = 2;
    static final int PARTS = 3;

    private static final String[] VALID = {"[A-ZÄÖÜ]{0,3}", "[A-Z]{0,2}", "([1-9][0-9]{0,3}[EH]?)?"};
    private static final String VALID_ABROAD = "[A-ZÄÖÜ0-9]{0,4}";

    private final boolean german;
    private final String[] parts;

    private Plate(boolean german, String... parts) {
        this.german = german;
        this.parts = parts;
    }

    String part(int part) {
        return parts[part];
    }

    /** @return dieses Kennzeichen, wenn das Zeichen dort nicht erlaubt ist */
    Plate typed(int part, String key) {
        return with(part, parts[part] + key.toUpperCase(Locale.GERMANY));
    }

    Plate shortened(int part) {
        String text = parts[part];
        return text.isEmpty() ? this : with(part, text.substring(0, text.length() - 1));
    }

    Plate with(int part, String text) {
        if (!text.matches(german ? VALID[part] : VALID_ABROAD)) {
            return this;
        }
        String[] changed = parts.clone();
        changed[part] = text;
        return new Plate(german, changed);
    }

    boolean isEmpty() {
        return equals(NONE);
    }

    boolean isComplete() {
        return german ? !parts[CITY].isEmpty() && !parts[NUMBER].isEmpty() : !isEmpty();
    }

    String write() {
        return parts[CITY] + "|" + parts[LETTERS] + "|" + parts[NUMBER];
    }

    /** @return ein leeres Kennzeichen, wenn der Text keines ergibt */
    static Plate read(String text, boolean german) {
        String[] saved = text.split("\\|", -1);
        Plate empty = new Plate(german, "", "", "");
        Plate plate = empty;
        for (int i = 0; i < PARTS && saved.length == PARTS; i++) {
            plate = plate.with(i, saved[i]);
        }
        return plate.isComplete() ? plate : empty;
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof Plate && ((Plate) other).write().equals(write());
    }

    @Override
    public int hashCode() {
        return write().hashCode();
    }

    @Override
    public String toString() {
        return (parts[CITY] + " " + parts[LETTERS] + " " + parts[NUMBER]).replace("  ", " ").trim();
    }
}
