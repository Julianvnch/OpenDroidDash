package app.opendroiddash.street;

import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.ByteBuffer;
import java.util.BitSet;
import java.util.TimeZone;

/**
 * Alle Straßenstücke, die der Wagen schon gefahren ist. In der Datei steht je Stück: Nummer in der Karte, Mitte
 * (Breite, Länge in 1e-5 Grad), Dezimeter mit Stadt-Kennzeichen, Tag (je 4 Byte). Neue Stücke werden nur angehängt.
 * Die Mitte erlaubt es, die Sammlung in eine neuere Karte zu übernehmen. Ohne Android-Abhängigkeit, damit testbar.
 */
public final class DrivenRoads {
    private static final int MAGIC = 0x53444731;
    private static final int HEADER = 8;
    private static final int RECORD = 20;
    /** So genau muss ein Stück in einer neueren Karte wieder liegen. */
    private static final double SAME_ROAD_METERS = 12;
    private static final long DAY_MS = 24L * 60 * 60 * 1000;

    private final StreetMap map;
    private final String city;
    private final File file;
    private final BitSet driven = new BitSet();
    private double cityMeters;
    private double allMeters;

    /** @param city Stadt, deren Straßen gezählt werden, leer für alle */
    DrivenRoads(StreetMap map, File file, String city) {
        this.map = map;
        this.city = city;
        this.file = file;
        try {
            load();
        } catch (IOException e) {
            // Unlesbar: Die Sammlung beginnt neu, sobald wieder gefahren wird.
            file.delete();
        }
    }

    private void load() throws IOException {
        File old = old(file);
        if (file.length() >= HEADER && read(null) != map.date() && !file.renameTo(old)) {
            throw new IOException("Nicht umbenannt");
        }
        if (file.length() >= HEADER) {
            if ((file.length() - HEADER) % RECORD != 0) {
                // Die Zündung ging mitten im Schreiben aus.
                try (RandomAccessFile cut = new RandomAccessFile(file, "rw")) {
                    cut.setLength(HEADER + (file.length() - HEADER) / RECORD * RECORD);
                }
            }
            read((bit, lat, lon, length, day) -> count(bit, length));
        } else {
            file.delete();
        }
        if (old.exists()) {
            // Auch nach einer Unterbrechung: Schon übernommene Stücke zählen nicht doppelt.
            read(old, (bit, lat, lon, length, day) -> transfer(lat / 1e5, lon / 1e5, day));
            old.delete();
        }
    }

    private static File old(File file) {
        return new File(file.getPath() + ".alt");
    }

    /** Vor einer anderen Karte: Beim nächsten Laden wird jedes Stück dort neu gesucht. */
    static void setAside(File file) {
        if (file.exists() && !old(file).exists()) {
            file.renameTo(old(file));
        }
    }

    private interface Reader {
        void onRoad(int bit, int lat, int lon, int length, int day) throws IOException;
    }

    /** @return Datenstand der Karte, zu der die Datei gehört */
    private int read(Reader reader) throws IOException {
        return read(file, reader);
    }

    private static int read(File file, Reader reader) throws IOException {
        try (DataInputStream in = new DataInputStream(new BufferedInputStream(new FileInputStream(file), 16384))) {
            if (in.readInt() != MAGIC) {
                throw new IOException("Falsche Kennung");
            }
            int date = in.readInt();
            for (long left = (file.length() - HEADER) / RECORD; reader != null && left > 0; left--) {
                reader.onRoad(in.readInt(), in.readInt(), in.readInt(), in.readInt(), in.readInt());
            }
            return date;
        }
    }

    private void count(int bit, int length) {
        driven.set(bit);
        double meters = (length >> 1) / 10.0;
        allMeters += meters;
        if ((length & 1) != 0) {
            cityMeters += meters;
        }
    }

    private void transfer(double latitude, double longitude, int day) throws IOException {
        StreetMap.Segment best = new StreetMap.Segment();
        best.meters = SAME_ROAD_METERS;
        map.visit(latitude, longitude, SAME_ROAD_METERS, found -> {
            if (found.meters < best.meters) {
                best.set(found);
            }
        });
        if (best.end != 0) {
            add(best, day);
        }
    }

    /** Merkt sich ein Stück. */
    synchronized void add(StreetMap.Segment segment, long time) throws IOException {
        add(segment, day(time));
    }

    private void add(StreetMap.Segment segment, int day) throws IOException {
        map.toHome(segment);
        int bit = map.bit(segment.end);
        if (driven.get(bit)) {
            return;
        }
        int length = (int) Math.round(segment.length * 10) << 1 | (map.isIn(segment.line, city) ? 1 : 0);
        segment.along = 0.5;
        ByteBuffer record = ByteBuffer.allocate(HEADER + RECORD);
        if (file.length() == 0) {
            record.putInt(MAGIC).putInt(map.date());
        }
        record.putInt(bit).putInt((int) Math.round(map.latitude(segment) * 1e5))
                .putInt((int) Math.round(map.longitude(segment) * 1e5)).putInt(length).putInt(day);
        try (FileOutputStream out = new FileOutputStream(file, true)) {
            out.write(record.array(), 0, record.position());
        }
        count(bit, length);
    }

    private static int day(long time) {
        return (int) ((time + TimeZone.getDefault().getOffset(time)) / DAY_MS);
    }

    /** Stand zum Zeichnen, unabhängig von weiteren Fahrten. */
    public synchronized StreetMap.Filter filter() {
        BitSet now = (BitSet) driven.clone();
        return now::get;
    }

    public synchronized boolean isEmpty() {
        return driven.isEmpty();
    }

    /** Verschiedene Straßen in der Stadt. */
    public synchronized double cityMeters() {
        return cityMeters;
    }

    public synchronized double allMeters() {
        return allMeters;
    }

    /** Straßen, die in diesem Zeitraum zum ersten Mal gefahren wurden. Liest die Datei. */
    public synchronized double newMeters(long from, long to) {
        double[] meters = {0};
        try {
            read((bit, lat, lon, length, day) -> {
                if (day >= day(from) && day < day(to)) {
                    meters[0] += (length >> 1) / 10.0;
                }
            });
        } catch (IOException e) {
            // Noch nichts gefahren.
        }
        return meters[0];
    }
}
