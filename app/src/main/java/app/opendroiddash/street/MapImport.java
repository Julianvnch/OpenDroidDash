package app.opendroiddash.street;

import android.annotation.SuppressLint;
import android.content.Context;
import android.util.Log;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.channels.FileChannel;

import app.opendroiddash.backup.Backups;
import app.opendroiddash.trips.TripService;

/**
 * Karte der eigenen Gegend vom USB-Stick, damit dafür niemand die App neu bauen muss. Sie liegt danach im Speicher der
 * App und gilt statt der eingebauten. Nicht im UI-Thread aufrufen.
 */
public final class MapImport {
    /** Weitere Zeichen bis zur Endung sind erlaubt, etwa der Name der Gegend. */
    private static final String NAME = "opendroiddash-map";
    /** So nennt scripts/map.sh die Datei. */
    private static final String BUILT = "strassen.bin";
    private static final long SPARE_BYTES = 20L * 1024 * 1024;

    public enum Result { READY, NO_STICK, NO_MAP, BROKEN }

    private MapImport() {
    }

    /** Legt die Karte bereit. Ab dem nächsten Start der App gilt sie, siehe {@link #applyPrepared}. */
    public static Result prepare(Context context) {
        if (Backups.sticks(context).isEmpty()) {
            return Result.NO_STICK;
        }
        File found = find(context);
        if (found == null) {
            return Result.NO_MAP;
        }
        File part = new File(context.getFilesDir(), "karte.teil");
        try {
            if (context.getFilesDir().getUsableSpace() < found.length() + SPARE_BYTES) {
                throw new IOException("Speicher voll");
            }
            copy(found, part);
            read(part).verify();
            if (!part.renameTo(prepared(context))) {
                throw new IOException("Nicht umbenannt");
            }
            return Result.READY;
        } catch (IOException | RuntimeException e) { // Je nach Schaden meldet Java es anders.
            Log.w("OpenDroidDash", "Karte nicht übernommen: " + found, e);
            part.delete();
            return Result.BROKEN;
        }
    }

    /** Die neueste Karte auf den eingesteckten Sticks oder null. */
    private static File find(Context context) {
        File newest = null;
        for (File folder : Backups.folders(context)) {
            File[] files = folder.listFiles();
            for (File file : files == null ? new File[0] : files) {
                if (isMap(file.getName()) && (newest == null || file.lastModified() > newest.lastModified())) {
                    newest = file;
                }
            }
        }
        return newest;
    }

    static boolean isMap(String name) {
        return name.equals(BUILT) || name.startsWith(NAME) && name.endsWith(".bin");
    }

    /**
     * Beim Start der App aufrufen, bevor etwas die Karte öffnet. Die gefahrenen Straßen werden danach neu zugeordnet,
     * auch die aus älteren Fahrten.
     */
    @SuppressLint("ApplySharedPref") // Muss stehen, bevor die neue Karte gilt.
    public static void applyPrepared(Context context) {
        File prepared = prepared(context);
        if (!prepared.exists()) {
            return;
        }
        // In dieser Reihenfolge geht es auch weiter, wenn mittendrin der Strom ausfällt.
        DrivenRoads.setAside(Streets.drivenFile(context));
        context.getSharedPreferences("streets", Context.MODE_PRIVATE).edit().clear().commit();
        TripService.importAgain(context, 0);
        if (!prepared.renameTo(file(context))) {
            Log.w("OpenDroidDash", "Karte nicht umbenannt");
        }
    }

    /** Karte vom Stick; gibt es nur, wenn schon eine geladen wurde. */
    static File file(Context context) {
        return new File(context.getFilesDir(), BUILT);
    }

    private static File prepared(Context context) {
        return new File(context.getFilesDir(), "strassen.neu");
    }

    static StreetMap read(File file) throws IOException {
        try (FileInputStream in = new FileInputStream(file)) {
            return new StreetMap(in.getChannel().map(FileChannel.MapMode.READ_ONLY, 0, file.length()));
        }
    }

    private static void copy(File from, File to) throws IOException {
        try (InputStream in = new FileInputStream(from); FileOutputStream out = new FileOutputStream(to)) {
            pour(in, out);
            out.getFD().sync();
        }
        if (to.length() != from.length()) {
            throw new IOException("Nicht vollständig kopiert");
        }
    }

    private static void pour(InputStream in, OutputStream out) throws IOException {
        byte[] buffer = new byte[65536];
        for (int count = in.read(buffer); count >= 0; count = in.read(buffer)) {
            out.write(buffer, 0, count);
        }
    }
}
