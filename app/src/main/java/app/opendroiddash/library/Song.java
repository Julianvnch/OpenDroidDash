package app.opendroiddash.library;

import java.io.File;

/** Eine Musikdatei auf dem Radio oder einem Stick. */
final class Song {
    final String path;
    final String title;
    /** Leer, wenn unbekannt. */
    final String artist;
    final String album;
    /** Millisekunden, 0 wenn unbekannt. */
    final long duration;
    /** Reihenfolge im Album. */
    final int number;

    Song(String path, String title, String artist, String album, long duration, int number) {
        this.path = path;
        this.title = title;
        this.artist = artist;
        this.album = album;
        this.duration = duration;
        this.number = number;
    }

    /** Ohne Angaben in der Datei bleibt der Dateiname, üblich ist "Interpret - Titel.mp3". */
    static Song fromFile(String path) {
        String name = new File(path).getName();
        int dot = name.lastIndexOf('.');
        name = (dot > 0 ? name.substring(0, dot) : name).replace('_', ' ').trim();
        name = name.replaceFirst("^\\d{1,3}\\s*[.\\-]\\s+", ""); // Titelnummer davor.
        int dash = name.indexOf(" - ");
        String artist = dash > 0 ? name.substring(0, dash).trim() : "";
        String title = dash > 0 ? name.substring(dash + 3).trim() : name;
        return new Song(path, title.isEmpty() ? name : title, artist, "", 0, 0);
    }

    String folder() {
        String folder = new File(path).getParent();
        return folder == null ? "" : folder;
    }

    /** Eine Zeile zum Speichern. Tabulatoren und Umbrüche kommen in den Angaben nicht vor. */
    String toLine() {
        return path + '\t' + clean(title) + '\t' + clean(artist) + '\t' + clean(album) + '\t' + duration + '\t' + number;
    }

    /** @return null bei einer beschädigten Zeile */
    static Song fromLine(String line) {
        String[] parts = line.split("\t", -1);
        try {
            return parts.length != 6 ? null : new Song(parts[0], parts[1], parts[2], parts[3],
                    Long.parseLong(parts[4]), Integer.parseInt(parts[5]));
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static String clean(String text) {
        return text.replaceAll("[\\t\\r\\n]+", " ");
    }
}
