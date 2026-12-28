package app.opendroiddash.library;

import android.content.Context;
import android.media.MediaMetadataRetriever;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Titel, Interpret und Album aus den Dateien selbst, falls Android sie (noch) nicht eingelesen hat.
 * Jede Datei wird nur einmal gelesen, auch über Neustarts hinweg.
 */
final class Tags {
    private static final int MAX_KNOWN = 20_000;
    private static final Map<String, Song> KNOWN = new HashMap<>();
    private static boolean loaded;
    private static boolean reading;

    private Tags() {
    }

    /** Schon gelesene Angaben oder null. Nicht im UI-Thread aufrufen. */
    static synchronized Song known(Context context, String path) {
        if (!loaded) {
            loaded = true;
            load(file(context));
        }
        return KNOWN.get(key(path));
    }

    /** @param done läuft im UI-Thread, wenn neue Angaben da sind */
    static synchronized void read(Context context, List<String> paths, Runnable done) {
        if (reading || paths.isEmpty()) {
            return;
        }
        reading = true;
        Thread thread = new Thread(() -> {
            for (String path : paths) {
                Song song = read(path);
                synchronized (Tags.class) {
                    KNOWN.put(key(path), song);
                }
            }
            synchronized (Tags.class) {
                save(file(context));
                reading = false;
            }
            new Handler(Looper.getMainLooper()).post(done);
        }, "musikangaben");
        thread.setPriority(Thread.MIN_PRIORITY);
        thread.start();
    }

    private static Song read(String path) {
        Song name = Song.fromFile(path);
        MediaMetadataRetriever file = new MediaMetadataRetriever();
        try {
            file.setDataSource(path);
            String title = text(file, MediaMetadataRetriever.METADATA_KEY_TITLE);
            String artist = text(file, MediaMetadataRetriever.METADATA_KEY_ARTIST);
            return new Song(path, title.isEmpty() ? name.title : title, artist.isEmpty() ? name.artist : artist,
                    text(file, MediaMetadataRetriever.METADATA_KEY_ALBUM),
                    number(text(file, MediaMetadataRetriever.METADATA_KEY_DURATION)),
                    number(text(file, MediaMetadataRetriever.METADATA_KEY_CD_TRACK_NUMBER)));
        } catch (RuntimeException e) { // Beschädigte Datei oder Stick abgezogen.
            return name;
        } finally {
            try {
                file.release();
            } catch (IOException | RuntimeException e) {
                // Beim Schließen ist nichts mehr zu retten.
            }
        }
    }

    private static String text(MediaMetadataRetriever file, int key) {
        String text = file.extractMetadata(key);
        return text == null ? "" : text.trim();
    }

    /** Titelnummern stehen auch als "3/12" in den Dateien. */
    static int number(String text) {
        try {
            return Integer.parseInt(text.split("/", 2)[0].trim());
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    /** Geänderte Dateien zählen als neue. */
    private static String key(String path) {
        File file = new File(path);
        return file.lastModified() + "/" + file.length() + path;
    }

    private static File file(Context context) {
        return new File(context.getFilesDir(), "musikangaben.txt");
    }

    private static void load(File file) {
        if (!file.exists()) {
            return;
        }
        try (BufferedReader in = new BufferedReader(
                new InputStreamReader(new FileInputStream(file), StandardCharsets.UTF_8))) {
            for (String line = in.readLine(); line != null; line = in.readLine()) {
                int tab = line.indexOf('\t');
                Song song = tab < 0 ? null : Song.fromLine(line.substring(tab + 1));
                if (song != null) {
                    KNOWN.put(line.substring(0, tab), song);
                }
            }
        } catch (IOException e) {
            Log.w("OpenDroidDash", "Musikangaben nicht lesbar", e);
        }
    }

    private static void save(File file) {
        if (KNOWN.size() > MAX_KNOWN) {
            KNOWN.clear(); // Viele verschiedene Sticks: lieber neu lesen als endlos wachsen.
        }
        File fresh = new File(file.getPath() + ".neu");
        try (BufferedWriter out = new BufferedWriter(
                new OutputStreamWriter(new FileOutputStream(fresh), StandardCharsets.UTF_8))) {
            for (Map.Entry<String, Song> song : KNOWN.entrySet()) {
                out.write(song.getKey() + '\t' + song.getValue().toLine() + '\n');
            }
        } catch (IOException e) {
            Log.w("OpenDroidDash", "Musikangaben nicht gespeichert", e);
            return;
        }
        if (!fresh.renameTo(file)) {
            Log.w("OpenDroidDash", "Musikangaben nicht ersetzt");
        }
    }
}
