package app.opendroiddash.phone;

import java.util.ArrayList;
import java.util.List;

/** Lieblingskontakte für die Kacheln neben dem Ziffernfeld. Ohne Android-Abhängigkeit, damit testbar. */
final class Favorites {
    static final int MAX = 6;

    /** In der Reihenfolge, in der sie dazukamen. */
    final List<Contact> contacts = new ArrayList<>();

    /** Je Zeile Nummer, Tabulator, Name. */
    static Favorites parse(String text) {
        Favorites favorites = new Favorites();
        for (String line : text.split("\n")) {
            int tab = line.indexOf('\t');
            if (tab > 0 && favorites.contacts.size() < MAX) {
                favorites.contacts.add(new Contact(line.substring(tab + 1), line.substring(0, tab)));
            }
        }
        return favorites;
    }

    String format() {
        StringBuilder text = new StringBuilder();
        for (Contact contact : contacts) {
            text.append(contact.number.replaceAll("\\s", "")).append('\t')
                    .append(contact.name.replaceAll("\\s+", " ")).append('\n');
        }
        return text.toString();
    }

    boolean contains(String number) {
        return indexOf(number) >= 0;
    }

    private int indexOf(String number) {
        for (int i = 0; i < contacts.size(); i++) {
            if (Numbers.same(contacts.get(i).number, number)) {
                return i;
            }
        }
        return -1;
    }

    /** @return false, wenn schon alle Kacheln belegt sind */
    boolean add(Contact contact) {
        if (contacts.size() >= MAX) {
            return false;
        }
        if (!contains(contact.number)) {
            contacts.add(contact);
        }
        return true;
    }

    void remove(String number) {
        int index = indexOf(number);
        if (index >= 0) {
            contacts.remove(index);
        }
    }

    /** Vorname groß, der Rest darunter. */
    static String[] lines(String name) {
        int space = name.indexOf(' ');
        return space < 0 ? new String[]{name, ""} : new String[]{name.substring(0, space), name.substring(space + 1)};
    }
}
