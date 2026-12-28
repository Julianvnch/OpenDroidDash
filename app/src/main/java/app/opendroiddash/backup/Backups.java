package app.opendroiddash.backup;

import android.annotation.SuppressLint;
import android.content.Context;
import android.os.Environment;
import android.util.Log;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;

import app.opendroiddash.trips.TripService;

/** Sicherungen auf dem USB-Stick anlegen, finden und zurückholen. Nicht im UI-Thread aufrufen. */
public final class Backups {
    private static final String TAG = "OpenDroidDash";
    private static final String NAME = "opendroiddash-backup-";
    /** Ältere löscht OpenDroidDash selbst, damit der Stick nicht vollläuft. */
    private static final int KEEP = 5;
    /** Reserve, damit das Schreiben nicht mittendrin scheitert. */
    private static final long SPARE_BYTES = 5L * 1024 * 1024;

    /** Eine gefundene Sicherung. */
    static final class Found {
        final File file;
        final Archive.Info info;

        private Found(File file, Archive.Info info) {
            this.file = file;
            this.info = info;
        }
    }

    private Backups() {
    }

    /** Eigene Ordner auf allen eingesteckten Sticks. */
    public static List<File> sticks(Context context) {
        List<File> sticks = new ArrayList<>();
        File[] folders = context.getExternalFilesDirs(null);
        for (int i = 1; i < folders.length; i++) { // Der erste ist der Speicher des Radios.
            if (folders[i] != null && Environment.MEDIA_MOUNTED.equals(Environment.getExternalStorageState(folders[i]))) {
                sticks.add(folders[i]);
            }
        }
        return sticks;
    }

    /** Wie {@link #sticks}, dazu jeweils die oberste Ebene, falls jemand eine Datei dorthin kopiert hat. */
    public static List<File> folders(Context context) {
        List<File> folders = new ArrayList<>();
        for (File stick : sticks(context)) {
            folders.add(stick);
            int end = stick.getPath().indexOf("/Android/data/");
            if (end > 0) {
                folders.add(new File(stick.getPath().substring(0, end)));
            }
        }
        return folders;
    }

    static Archive.Info now(Context context) {
        return Archive.info(context.getFilesDir(), System.currentTimeMillis());
    }

    /** @return true, wenn die Sicherung geschrieben und vollständig wieder gelesen wurde */
    @SuppressLint("ApplySharedPref") // Wartet, bis geänderte Einstellungen in ihrer Datei stehen.
    static boolean save(Context context) {
        for (String name : Archive.SETTINGS) {
            context.getSharedPreferences(name, Context.MODE_PRIVATE).edit().commit();
        }
        long time = System.currentTimeMillis();
        String name = NAME + new SimpleDateFormat("yyyy-MM-dd-HHmmss", Locale.ROOT).format(new Date(time)) + ".zip";
        boolean saved = false;
        for (File stick : sticks(context)) {
            File next = new File(stick, name + ".neu");
            try (FileOutputStream out = new FileOutputStream(next)) {
                if (stick.getUsableSpace() < SPARE_BYTES) {
                    throw new IOException("Stick voll");
                }
                Archive.write(context.getFilesDir(), settings(context), time, out);
                out.getFD().sync();
            } catch (IOException e) {
                Log.w(TAG, "Nicht gesichert auf " + stick, e);
                next.delete();
                continue;
            }
            try {
                Archive.unpack(next, null);
                if (!next.renameTo(new File(stick, name))) {
                    throw new IOException("Nicht umbenannt");
                }
                saved = true;
                removeOld(stick);
            } catch (IOException | RuntimeException e) {
                Log.w(TAG, "Sicherung unvollständig auf " + stick, e);
                next.delete();
            }
        }
        return saved;
    }

    private static void removeOld(File stick) {
        List<File> files = files(stick);
        for (int i = KEEP; i < files.size(); i++) {
            files.get(i).delete();
        }
    }

    /** Sicherungen in einem Ordner, die neueste zuerst. */
    private static List<File> files(File folder) {
        List<File> files = new ArrayList<>();
        File[] all = folder.listFiles();
        for (File file : all == null ? new File[0] : all) {
            if (file.getName().startsWith(NAME) && file.getName().endsWith(".zip")) {
                files.add(file);
            }
        }
        Collections.sort(files, (one, other) -> other.getName().compareTo(one.getName()));
        return files;
    }

    /** Alle Sicherungen auf den Sticks, die neueste zuerst. */
    static List<Found> find(Context context) {
        List<Found> found = new ArrayList<>();
        for (File folder : folders(context)) {
            for (File file : files(folder)) {
                try {
                    found.add(new Found(file, Archive.readInfo(file)));
                } catch (IOException | RuntimeException e) {
                    Log.w(TAG, "Keine lesbare Sicherung: " + file, e);
                }
            }
        }
        Collections.sort(found, (one, other) -> Long.compare(other.info.time, one.info.time));
        return found;
    }

    /**
     * Legt eine Sicherung bereit. Eingesetzt wird sie erst beim nächsten Start von {@link #applyPrepared}, bevor
     * irgendetwas die alten Daten liest. So bleibt auch bei Stromausfall immer ein ganzer Stand übrig.
     */
    static boolean prepare(Context context, File file) {
        File next = new File(context.getFilesDir(), "sicherung.neu");
        delete(next);
        try {
            Archive.unpack(file, next);
            File ready = ready(context);
            delete(ready);
            if (!next.renameTo(ready)) {
                throw new IOException("Nicht umbenannt");
            }
            return true;
        } catch (IOException | RuntimeException e) { // Je nach Schaden meldet Android es anders.
            Log.w(TAG, "Sicherung nicht lesbar", e);
            delete(next);
            return false;
        }
    }

    /** Als Erstes beim Start der App aufrufen. */
    public static void applyPrepared(Context context) {
        File ready = ready(context);
        if (!ready.isDirectory()) {
            return;
        }
        try {
            long newest = Archive.apply(ready, context.getFilesDir(), settings(context));
            TripService.importAgain(context, newest);
        } catch (IOException e) {
            Log.w(TAG, "Sicherung nicht ganz zurückgeholt", e);
            return; // Beim nächsten Start geht es dort weiter.
        }
        delete(ready);
    }

    private static File ready(Context context) {
        return new File(context.getFilesDir(), "sicherung");
    }

    private static File settings(Context context) {
        return new File(context.getApplicationInfo().dataDir, "shared_prefs");
    }

    private static void delete(File file) {
        File[] files = file.listFiles();
        for (File inner : files == null ? new File[0] : files) {
            delete(inner);
        }
        file.delete();
    }
}
