package app.opendroiddash.library;

import android.content.Context;
import android.database.Cursor;
import android.provider.MediaStore;
import android.util.Log;

import java.io.File;
import java.text.Collator;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import app.opendroiddash.util.Words;

/** Die Musik auf dem Radio und auf eingesteckten Speichern. */
final class Library {
    private static final Set<String> TYPES = new HashSet<>(
            Arrays.asList("mp3", "flac", "m4a", "aac", "ogg", "opus", "wav"));
    /** Töne von Android und Daten anderer Apps. */
    private static final Set<String> SKIPPED = new HashSet<>(
            Arrays.asList("android", "ringtones", "alarms", "notifications", "podcasts"));
    private static final int MAX_DEPTH = 6;
    private static final int MAX_FILES = 10_000;

    /** Nach Titel sortiert. */
    final List<Song> songs;
    /** Dateien, von denen bisher nur der Name bekannt ist. */
    final List<String> unread;

    private Library(List<Song> songs, List<String> unread) {
        this.songs = songs;
        this.unread = unread;
    }

    /** Nicht im UI-Thread aufrufen. */
    static Library load(Context context) {
        Map<String, Song> found = new LinkedHashMap<>();
        fromAndroid(context, found);
        // Frisch eingesteckte Sticks hat Android noch nicht eingelesen, manche Firmware tut es nie.
        List<String> files = new ArrayList<>();
        for (File folder : context.getExternalFilesDirs(null)) {
            int end = folder == null ? -1 : folder.getPath().indexOf("/Android/");
            if (end > 0) {
                search(new File(folder.getPath().substring(0, end)), MAX_DEPTH, files);
            }
        }
        List<String> unread = new ArrayList<>();
        for (String path : files) {
            if (!found.containsKey(path)) {
                Song known = Tags.known(context, path);
                found.put(path, known == null ? Song.fromFile(path) : known);
                if (known == null) {
                    unread.add(path);
                }
            }
        }
        List<Song> songs = new ArrayList<>(found.values());
        Collator order = Collator.getInstance(Words.locale());
        Collections.sort(songs, (a, b) -> order.compare(a.title, b.title));
        return new Library(songs, unread);
    }

    private static void fromAndroid(Context context, Map<String, Song> found) {
        String[] columns = {MediaStore.Audio.Media.DATA, MediaStore.Audio.Media.TITLE,
                MediaStore.Audio.Media.ARTIST, MediaStore.Audio.Media.ALBUM,
                MediaStore.Audio.Media.DURATION, MediaStore.Audio.Media.TRACK};
        try (Cursor cursor = context.getContentResolver().query(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                columns, MediaStore.Audio.Media.IS_MUSIC + "!=0", null, null)) {
            while (cursor != null && cursor.moveToNext()) {
                String path = cursor.getString(0);
                // Android merkt sich auch Dateien von Sticks, die nicht mehr stecken.
                if (path == null || !new File(path).canRead()) {
                    continue;
                }
                Song name = Song.fromFile(path);
                String artist = known(cursor.getString(2));
                // Ohne Angaben in der Datei nennt Android als Titel nur den Dateinamen.
                String title = artist.isEmpty() && !name.artist.isEmpty() ? name.title : known(cursor.getString(1));
                found.put(path, new Song(path, title.isEmpty() ? name.title : title,
                        artist.isEmpty() ? name.artist : artist, known(cursor.getString(3)),
                        cursor.getLong(4), cursor.getInt(5)));
            }
        } catch (RuntimeException e) { // Manche Firmware hat keine brauchbare Medienliste.
            Log.w("OpenDroidDash", "Medienliste nicht lesbar", e);
        }
    }

    private static String known(String text) {
        return text == null || text.equals(MediaStore.UNKNOWN_STRING) ? "" : text.trim();
    }

    private static void search(File folder, int depth, List<String> found) {
        File[] files = folder.listFiles();
        if (files == null) {
            return;
        }
        for (File file : files) {
            String name = file.getName().toLowerCase(Locale.ROOT);
            int dot = name.lastIndexOf('.');
            if (dot == 0 || found.size() >= MAX_FILES) {
                continue; // Versteckt, oder ein ganzes Archiv.
            }
            if (dot > 0 && TYPES.contains(name.substring(dot + 1)) && file.isFile()) {
                found.add(file.getPath());
            } else if (depth > 0 && !SKIPPED.contains(name)) {
                search(file, depth - 1, found); // Bei anderen Dateien liefert listFiles null.
            }
        }
    }
}
