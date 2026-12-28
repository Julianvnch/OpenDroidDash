package app.opendroiddash.library;

import java.io.File;
import java.text.Collator;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import app.opendroiddash.util.Words;

/** Titel, die zusammengehören: ein Album, ein Interpret oder ein Ordner. */
final class Group {
    enum Kind {ALBUM, ARTIST, FOLDER}

    /** Leer, wenn die Dateien nichts dazu sagen. */
    final String name;
    /** Unterscheidet auch gleichnamige Ordner. */
    final String key;
    final List<Song> songs = new ArrayList<>();

    private Group(String name, String key) {
        this.name = name;
        this.key = key;
    }

    /** Gemeinsamer Interpret oder leer, wenn es verschiedene sind. */
    String artist() {
        String artist = songs.get(0).artist;
        for (Song song : songs) {
            if (!song.artist.equalsIgnoreCase(artist)) {
                return "";
            }
        }
        return artist;
    }

    boolean contains(String path) {
        for (Song song : songs) {
            if (song.path.equals(path)) {
                return true;
            }
        }
        return false;
    }

    /** Nach Namen sortiert, Unbekanntes am Ende. */
    static List<Group> of(List<Song> songs, Kind kind) {
        Map<String, Group> groups = new LinkedHashMap<>();
        for (Song song : songs) {
            String name = kind == Kind.ALBUM ? song.album : kind == Kind.ARTIST ? song.artist
                    : new File(song.folder()).getName();
            // Gleichnamige Ordner können auf verschiedenen Speichern liegen.
            String key = kind == Kind.FOLDER ? song.folder() : name.toLowerCase(Locale.ROOT);
            Group group = groups.get(key);
            if (group == null) {
                group = new Group(name, key);
                groups.put(key, group);
            }
            group.songs.add(song);
        }
        List<Group> result = new ArrayList<>(groups.values());
        Collator order = Collator.getInstance(Words.locale());
        Collections.sort(result, (a, b) -> a.name.isEmpty() != b.name.isEmpty()
                ? (a.name.isEmpty() ? 1 : -1) : order.compare(a.name, b.name));
        if (kind == Kind.ALBUM) {
            for (Group group : result) {
                Collections.sort(group.songs, (a, b) -> a.number != b.number
                        ? Integer.compare(a.number, b.number) : order.compare(a.title, b.title));
            }
        }
        return result;
    }
}
