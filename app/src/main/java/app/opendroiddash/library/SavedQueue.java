package app.opendroiddash.library;

import android.annotation.SuppressLint;
import android.content.Context;
import android.content.SharedPreferences;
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
import java.util.ArrayList;
import java.util.List;

/** Merkt sich Liste, Titel und Stelle, damit es nach dem Abstellen des Wagens dort weitergeht. */
final class SavedQueue {
    private final File file;
    private final SharedPreferences prefs;

    SavedQueue(Context context) {
        file = new File(context.getFilesDir(), "musikliste.txt");
        prefs = context.getSharedPreferences("music", Context.MODE_PRIVATE);
    }

    boolean exists() {
        return file.length() > 0;
    }

    void save(List<Song> songs) {
        File fresh = new File(file.getPath() + ".neu");
        try (BufferedWriter out = new BufferedWriter(
                new OutputStreamWriter(new FileOutputStream(fresh), StandardCharsets.UTF_8))) {
            for (Song song : songs) {
                out.write(song.toLine());
                out.write('\n');
            }
        } catch (IOException e) {
            Log.w("OpenDroidDash", "Musikliste nicht gespeichert", e);
            return;
        }
        if (!fresh.renameTo(file)) {
            Log.w("OpenDroidDash", "Musikliste nicht ersetzt");
        }
    }

    List<Song> load() {
        List<Song> songs = new ArrayList<>();
        try (BufferedReader in = new BufferedReader(
                new InputStreamReader(new FileInputStream(file), StandardCharsets.UTF_8))) {
            for (String line = in.readLine(); line != null; line = in.readLine()) {
                Song song = Song.fromLine(line);
                if (song != null) {
                    songs.add(song);
                }
            }
        } catch (IOException e) {
            Log.w("OpenDroidDash", "Musikliste nicht lesbar", e);
        }
        return songs;
    }

    /** Schreibt sofort, denn beim Abstellen des Wagens kann der Strom gleich weg sein. */
    @SuppressLint("ApplySharedPref") // Läuft im Thread der Musik, nicht im UI-Thread.
    void savePlace(int current, int position) {
        prefs.edit().putInt("current", current).putInt("position", position).commit();
    }

    void saveModes(Queue queue) {
        prefs.edit().putBoolean("shuffle", queue.isShuffled()).putString("repeat", queue.repeat.name()).apply();
    }

    int current(int size) {
        return Math.min(Math.max(0, prefs.getInt("current", 0)), size - 1);
    }

    int position() {
        return prefs.getInt("position", 0);
    }

    boolean shuffle() {
        return prefs.getBoolean("shuffle", false);
    }

    Queue.Repeat repeat() {
        try {
            return Queue.Repeat.valueOf(prefs.getString("repeat", ""));
        } catch (IllegalArgumentException e) {
            return Queue.Repeat.OFF;
        }
    }
}
