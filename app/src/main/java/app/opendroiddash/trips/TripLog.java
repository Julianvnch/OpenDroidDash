package app.opendroiddash.trips;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.Map;
import java.util.TreeMap;

/**
 * Eine Zeile je abgeschlossener Fahrt: Beginn, Meter, Sekunden. So bleibt der Monatsrückblick vollständig, auch wenn
 * die Aufzeichnungen selbst nach 200 Fahrten gelöscht werden.
 */
final class TripLog {
    static final class Entry {
        final double meters;
        final int seconds;

        Entry(double meters, int seconds) {
            this.meters = meters;
            this.seconds = seconds;
        }
    }

    /** Dienst und Seite greifen auf dieselbe Datei zu. */
    private static final Object LOCK = new Object();

    private final File file;

    TripLog(File file) {
        this.file = file;
    }

    Map<Long, Entry> read() {
        synchronized (LOCK) {
            Map<Long, Entry> entries = new TreeMap<>();
            try (BufferedReader in = new BufferedReader(new InputStreamReader(new FileInputStream(file), "UTF-8"))) {
                for (String line = in.readLine(); line != null; line = in.readLine()) {
                    String[] parts = line.split(" ");
                    try {
                        entries.put(Long.parseLong(parts[0]),
                                new Entry(Integer.parseInt(parts[1]), Integer.parseInt(parts[2])));
                    } catch (RuntimeException e) {
                        // Beschädigte Zeile.
                    }
                }
            } catch (IOException e) {
                // Noch keine Fahrt.
            }
            return entries;
        }
    }

    void put(Trip trip) throws IOException {
        synchronized (LOCK) {
            Map<Long, Entry> entries = read();
            entries.put(trip.start, new Entry(Math.round(trip.meters), trip.duration()));
            write(entries);
        }
    }

    void remove(long start) throws IOException {
        synchronized (LOCK) {
            Map<Long, Entry> entries = read();
            if (entries.remove(start) != null) {
                write(entries);
            }
        }
    }

    /** Erst vollständig daneben schreiben: Die Zündung kann jederzeit ausgehen. */
    private void write(Map<Long, Entry> entries) throws IOException {
        StringBuilder text = new StringBuilder();
        for (Map.Entry<Long, Entry> entry : entries.entrySet()) {
            text.append(entry.getKey()).append(' ').append(Math.round(entry.getValue().meters)).append(' ')
                    .append(entry.getValue().seconds).append('\n');
        }
        File next = new File(file.getPath() + ".neu");
        try (FileOutputStream out = new FileOutputStream(next)) {
            out.write(text.toString().getBytes("UTF-8"));
            out.getFD().sync();
        }
        if (!next.renameTo(file)) {
            throw new IOException("Nicht umbenannt");
        }
    }
}
