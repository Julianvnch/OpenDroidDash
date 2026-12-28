package app.opendroiddash.trips;

import java.io.DataInputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.io.BufferedInputStream;
import java.io.FileInputStream;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Eine Datei je Fahrt, benannt nach ihrem Beginn. Je Messpunkt 14 Byte: Sekunde, Breite, Länge (je 4), km/h (2).
 * Punkte werden nur angehängt: Schaltet die Zündung den Strom ab, fehlen höchstens die letzten Sekunden.
 */
final class TripFiles {
    private static final String SUFFIX = ".fahrt";
    private static final int RECORD = 14;

    private final File folder;

    TripFiles(File folder) {
        this.folder = folder;
    }

    /** Beginn aller gespeicherten Fahrten, die neueste zuerst. */
    List<Long> list() {
        List<Long> starts = new ArrayList<>();
        String[] names = folder.list();
        for (String name : names == null ? new String[0] : names) {
            if (name.matches("\\d{1,18}\\" + SUFFIX)) {
                starts.add(Long.parseLong(name.substring(0, name.length() - SUFFIX.length())));
            }
        }
        Collections.sort(starts, Collections.reverseOrder());
        return starts;
    }

    /** Ein unvollständiger letzter Punkt wird übergangen. */
    Trip read(long start) throws IOException {
        File file = file(start);
        Trip trip = new Trip(start);
        try (DataInputStream in = new DataInputStream(new BufferedInputStream(new FileInputStream(file)))) {
            for (long left = file.length() / RECORD; left > 0; left--) {
                trip.add(in.readInt(), in.readInt(), in.readInt(), in.readShort());
            }
        }
        return trip;
    }

    FileOutputStream append(long start) throws IOException {
        if (!folder.isDirectory() && !folder.mkdirs()) {
            throw new IOException("Kein Ordner " + folder);
        }
        File file = file(start);
        if (file.length() % RECORD != 0) {
            try (RandomAccessFile cut = new RandomAccessFile(file, "rw")) {
                cut.setLength(file.length() / RECORD * RECORD);
            }
        }
        return new FileOutputStream(file, true);
    }

    static byte[] record(Trip trip, int index) {
        return ByteBuffer.allocate(RECORD).putInt(trip.seconds[index]).putInt(trip.lat[index])
                .putInt(trip.lon[index]).putShort((short) trip.kmh[index]).array();
    }

    /** Löscht nur die Aufzeichnung, im Monatsrückblick zählt die Fahrt weiter. */
    void discard(long start) {
        file(start).delete();
    }

    /** Löscht die Fahrt ganz. */
    void delete(long start) throws IOException {
        discard(start);
        log().remove(start);
    }

    TripLog log() {
        return new TripLog(new File(folder, "uebersicht.txt"));
    }

    private File file(long start) {
        return new File(folder, start + SUFFIX);
    }
}
