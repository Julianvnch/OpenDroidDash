package app.opendroiddash.street;

import java.nio.ByteBuffer;
import java.nio.charset.Charset;
import java.util.HashMap;
import java.util.Map;

/**
 * Straßenkarte aus {@code assets/strassen.bin}, erzeugt von {@code scripts/RoadMap.java}. Sie
 * bleibt in der Datei; gelesen werden nur die Zellen rund um den Standort. Ohne Android-Abhängigkeit,
 * damit testbar.
 *
 * <p>Aufbau: Kennung, Datenstand, Ursprung, Zellgröße (1e-5 Grad), Zeilen, Spalten, Anzahl Texte,
 * Anzahl Limits; Anfänge der Texte; Anfänge der Zellen; Limits (je 8 Byte: Limit, anderes Limit, Wochentage,
 * leer, von, bis); Texte; Zellen. Eine Zelle enthält Linienzüge: Straße, Nummer, Ort (je 2 Byte), Limit in
 * Zeichenrichtung und dagegen, Einbahnstraße, Punktzahl (je 1), dann je Punkt Breite und Länge (je 2).
 */
public final class StreetMap {
    private static final int MAGIC = 0x53444B32;
    private static final int HEADER = 10 * 4;
    private static final int DEMO_DATE = 19700101;
    private static final int LINE_HEADER = 10;
    /** Meter je 1e-5 Grad Breite. */
    private static final double METERS = 1.1132;

    /** Gerades Stück einer Straße zwischen zwei Kartenpunkten, dazu der Punkt darauf, der dem gesuchten Ort am nächsten ist. */
    static final class Segment {
        /** Straße, zu der das Stück gehört, für {@link #street}, {@link #info} und {@link #isOneway}. */
        int line;
        /** Kennzahl des Stücks: Lage seines Endpunkts in der Datei. */
        int end;
        int cell;
        /** Abstand zum gesuchten Ort. */
        double meters;
        /** Richtung in Grad, 0 = Norden. */
        double bearing;
        double length;
        /** Lage des nächsten Punkts auf dem Stück, 0 bis 1. */
        double along;

        void set(Segment other) {
            line = other.line;
            end = other.end;
            cell = other.cell;
            meters = other.meters;
            bearing = other.bearing;
            length = other.length;
            along = other.along;
        }
    }

    interface Visitor {
        /** @param segment wird wiederverwendet, zum Merken also kopieren */
        void onSegment(Segment segment);
    }

    /** Bedeutung einer Straße für die Zeichnung, die wichtigste zuletzt. */
    public static final int MINOR = 0;
    public static final int MAIN = 1;
    public static final int FEDERAL = 2;
    public static final int MOTORWAY = 3;

    /** Ab diesem Limit ist es keine Wohnstraße und kein Feldweg. */
    private static final int MAIN_LIMIT = 70;

    /** Nimmt Linienzüge zum Zeichnen entgegen. */
    public interface Painter {
        void onLine(int kind);

        void onPoint(double latitude, double longitude);
    }

    /** Wählt beim Zeichnen einzelne Straßenstücke aus. */
    public interface Filter {
        boolean accepts(int segment);
    }

    private final ByteBuffer data;
    private final int originLat;
    private final int originLon;
    private final int cellLat;
    private final int cellLon;
    private final int rows;
    private final int columns;
    private final int cellIndex;
    private final int limits;
    private final int names;
    private final int cells;

    StreetMap(ByteBuffer data) {
        this.data = data;
        if (data.getInt(0) != MAGIC) {
            throw new IllegalArgumentException("Keine Straßenkarte");
        }
        originLat = data.getInt(8);
        originLon = data.getInt(12);
        cellLat = data.getInt(16);
        cellLon = data.getInt(20);
        rows = data.getInt(24);
        columns = data.getInt(28);
        cellIndex = HEADER + (data.getInt(32) + 1) * 4;
        limits = cellIndex + (rows * columns + 1) * 4;
        names = limits + data.getInt(36) * 8;
        cells = names + data.getInt(cellIndex - 4);
    }

    /**
     * Liest eine fremde Datei einmal ganz. Ein Fehler darin würde die App sonst erst während der Fahrt beenden.
     *
     * @throws RuntimeException wenn etwas fehlt oder nicht zusammenpasst
     */
    void verify() {
        int texts = data.getInt(32);
        int count = rows * columns;
        check(rows > 0 && columns > 0 && cellLat > 0 && cellLon > 0 && (long) rows * columns < data.limit());
        check(cells + data.getInt(cellIndex + count * 4) == data.limit());
        for (int i = 0; i < texts; i++) {
            check(data.getInt(HEADER + i * 4) <= data.getInt(HEADER + i * 4 + 4));
        }
        for (int cell = 0; cell < count; cell++) {
            int at = cells + data.getInt(cellIndex + cell * 4);
            int end = cells + data.getInt(cellIndex + cell * 4 + 4);
            check(at >= cells && at <= end && end <= data.limit());
            while (at < end) {
                int points = data.get(at + 9) & 0xFF;
                check(points > 1 && street(at) < texts && (data.getShort(at + 2) & 0xFFFF) < texts
                        && (data.getShort(at + 4) & 0xFFFF) < texts
                        && (data.get(at + 6) & 0xFF) < data.getInt(36) && (data.get(at + 7) & 0xFF) < data.getInt(36));
                at += LINE_HEADER;
                for (int i = 1; i < points; i++) {
                    int home = homeCell(cell, at + i * 4);
                    check(home >= 0 && home < count);
                }
                at += points * 4;
            }
            check(at == end);
        }
    }

    private static void check(boolean valid) {
        if (!valid) {
            throw new IllegalArgumentException("Straßenkarte beschädigt");
        }
    }

    /** Datenstand als JJJJMMTT. */
    int date() {
        return data.getInt(4);
    }

    /** true für die erfundene Insel, die ohne eigene Karte mitkommt. Alle anderen stammen aus OpenStreetMap. */
    public boolean isDemo() {
        return date() == DEMO_DATE;
    }

    /** Breite und Länge der Mitte und die größere Ausdehnung in Metern. */
    public double[] area() {
        double latitude = (originLat + rows * cellLat / 2.0) / 1e5;
        return new double[]{latitude, (originLon + columns * cellLon / 2.0) / 1e5,
                Math.max(rows * cellLat * METERS, columns * cellLon * METERS * Math.cos(Math.toRadians(latitude)))};
    }

    /** Kennzahl des Straßennamens, 0 bei Straßen ohne Namen und Nummer, etwa Auffahrten. */
    int street(int line) {
        return data.getShort(line) & 0xFFFF;
    }

    boolean isOneway(int line) {
        return data.get(line + 8) != 0;
    }

    /**
     * @param forward      Fahrt in Zeichenrichtung; null, wenn die Richtung unbekannt ist
     * @param minuteOfWeek Ortszeit in Minuten seit Montag 0 Uhr
     */
    StreetInfo info(int line, Boolean forward, int minuteOfWeek) {
        int there = limit(data.get(line + 6) & 0xFF, minuteOfWeek);
        int back = isOneway(line) ? there : limit(data.get(line + 7) & 0xFF, minuteOfWeek);
        int limit = forward == null ? there == back ? there : StreetInfo.UNKNOWN : forward ? there : back;
        return new StreetInfo(text(street(line)), text(data.getShort(line + 2) & 0xFFFF),
                text(data.getShort(line + 4) & 0xFFFF), limit);
    }

    private int limit(int index, int minuteOfWeek) {
        int at = limits + index * 8;
        int other = data.get(at + 1) & 0xFF;
        if (other == 0 || !applies(data.get(at + 2), data.getShort(at + 4), data.getShort(at + 6), minuteOfWeek)) {
            return data.get(at) & 0xFF;
        }
        return other;
    }

    /** Reicht der Zeitraum über Mitternacht, zählt der Tag, an dem er beginnt. */
    static boolean applies(int days, int from, int to, int minuteOfWeek) {
        int day = minuteOfWeek / 1440;
        int minute = minuteOfWeek % 1440;
        if (from > to && minute < to) {
            day = (day + 6) % 7;
        } else if (minute < from || from < to && minute >= to) {
            return false;
        }
        return (days >> day & 1) != 0;
    }

    private String text(int index) {
        int start = data.getInt(HEADER + index * 4);
        byte[] text = new byte[data.getInt(HEADER + index * 4 + 4) - start];
        for (int i = 0; i < text.length; i++) {
            text[i] = data.get(names + start + i);
        }
        return new String(text, Charset.forName("UTF-8"));
    }

    /** Meldet alle Straßen im Ausschnitt, die mindestens so wichtig sind wie {@code kind}. */
    public void paint(double south, double west, double north, double east, int kind, Painter painter) {
        paint(south, west, north, east, kind, null, painter);
    }

    /** @param filter meldet nur diese Straßenstücke; null = alle */
    public void paint(double south, double west, double north, double east, int kind, Filter filter,
            Painter painter) {
        int top = Math.min(rows - 1, (int) Math.floor((north * 1e5 - originLat) / cellLat));
        int right = Math.min(columns - 1, (int) Math.floor((east * 1e5 - originLon) / cellLon));
        for (int row = Math.max(0, (int) Math.floor((south * 1e5 - originLat) / cellLat)); row <= top; row++) {
            for (int column = Math.max(0, (int) Math.floor((west * 1e5 - originLon) / cellLon));
                    column <= right; column++) {
                paintCell(row, column, kind, filter, painter);
            }
        }
    }

    private void paintCell(int row, int column, int kind, Filter filter, Painter painter) {
        int cell = row * columns + column;
        int at = cells + data.getInt(cellIndex + cell * 4);
        int end = cells + data.getInt(cellIndex + cell * 4 + 4);
        while (at < end) {
            int points = data.get(at + 9) & 0xFF;
            int lineKind = kind(at);
            at += LINE_HEADER;
            if (lineKind >= kind) {
                boolean drawing = false;
                for (int i = 1; i < points; i++) {
                    boolean wanted = filter == null || filter.accepts(bit(at + i * 4));
                    if (wanted && !drawing) {
                        painter.onLine(lineKind);
                        paintPoint(row, column, at + i * 4 - 4, painter);
                    }
                    if (wanted) {
                        paintPoint(row, column, at + i * 4, painter);
                    }
                    drawing = wanted;
                }
            }
            at += points * 4;
        }
    }

    private void paintPoint(int row, int column, int at, Painter painter) {
        painter.onPoint((originLat + row * cellLat + data.getShort(at)) / 1e5,
                (originLon + column * cellLon + data.getShort(at + 2)) / 1e5);
    }

    private int kind(int line) {
        int number = data.getShort(line + 2) & 0xFFFF;
        if (number != 0) {
            byte first = data.get(names + data.getInt(HEADER + number * 4));
            return first == 'A' ? MOTORWAY : first == 'B' ? FEDERAL : MAIN;
        }
        int limit = data.get(limits + (data.get(line + 6) & 0xFF) * 8) & 0xFF;
        return limit >= MAIN_LIMIT && limit != StreetInfo.UNLIMITED ? MAIN : MINOR;
    }

    /** Meldet alle Straßenstücke im Umkreis, manche mehrfach. */
    void visit(double latitude, double longitude, double radius, Visitor visitor) {
        double lat = latitude * 1e5 - originLat;
        double lon = longitude * 1e5 - originLon;
        double metersLon = METERS * Math.cos(Math.toRadians(latitude));
        int top = (int) Math.floor((lat + radius / METERS) / cellLat);
        int right = (int) Math.floor((lon + radius / metersLon) / cellLon);
        for (int row = (int) Math.floor((lat - radius / METERS) / cellLat); row <= top; row++) {
            for (int column = (int) Math.floor((lon - radius / metersLon) / cellLon); column <= right; column++) {
                if (row >= 0 && row < rows && column >= 0 && column < columns) {
                    visitCell(row * columns + column, lat - row * cellLat, lon - column * cellLon,
                            metersLon, radius, visitor);
                }
            }
        }
    }

    private void visitCell(int cell, double lat, double lon, double metersLon, double radius,
            Visitor visitor) {
        Segment segment = new Segment();
        segment.cell = cell;
        int at = cells + data.getInt(cellIndex + cell * 4);
        int end = cells + data.getInt(cellIndex + cell * 4 + 4);
        while (at < end) {
            segment.line = at;
            int points = data.get(at + 9) & 0xFF;
            at += LINE_HEADER;
            double fromY = (data.getShort(at) - lat) * METERS;
            double fromX = (data.getShort(at + 2) - lon) * metersLon;
            for (int i = 1; i < points; i++) {
                double toY = (data.getShort(at + i * 4) - lat) * METERS;
                double toX = (data.getShort(at + i * 4 + 2) - lon) * metersLon;
                double dx = toX - fromX;
                double dy = toY - fromY;
                double square = dx * dx + dy * dy;
                double along = square == 0 ? 0 : Math.max(0, Math.min(1, -(fromX * dx + fromY * dy) / square));
                double meters = Math.hypot(fromX + along * dx, fromY + along * dy);
                if (meters <= radius) {
                    segment.end = at + i * 4;
                    segment.meters = meters;
                    segment.along = along;
                    segment.length = Math.sqrt(square);
                    segment.bearing = Math.toDegrees(Math.atan2(dx, dy));
                    visitor.onSegment(segment);
                }
                fromX = toX;
                fromY = toY;
            }
            at += points * 4;
        }
    }

    /** Nächster Punkt auf dem Stück in Grad. */
    double latitude(Segment segment) {
        double from = data.getShort(segment.end - 4);
        return (originLat + segment.cell / columns * cellLat
                + from + (data.getShort(segment.end) - from) * segment.along) / 1e5;
    }

    double longitude(Segment segment) {
        double from = data.getShort(segment.end - 2);
        return (originLon + segment.cell % columns * cellLon
                + from + (data.getShort(segment.end + 2) - from) * segment.along) / 1e5;
    }

    /** Fortlaufende Nummer eines Stücks für eine Bitmenge. */
    int bit(int segmentEnd) {
        return (segmentEnd - cells) / 2;
    }

    /** Zelle, in der die Mitte des Stücks liegt. */
    private int homeCell(int cell, int end) {
        int lat = cell / columns * cellLat + (data.getShort(end - 4) + data.getShort(end)) / 2;
        int lon = cell % columns * cellLon + (data.getShort(end - 2) + data.getShort(end + 2)) / 2;
        return lat / cellLat * columns + lon / cellLon;
    }

    /**
     * Stücke über den Rand einer Zelle stehen in jeder berührten Zelle. Damit keins doppelt zählt, gilt das in der
     * Zelle seiner Mitte.
     */
    void toHome(Segment segment) {
        int home = homeCell(segment.cell, segment.end);
        if (home == segment.cell) {
            return;
        }
        int lat = (segment.cell / columns - home / columns) * cellLat;
        int lon = (segment.cell % columns - home % columns) * cellLon;
        int at = cells + data.getInt(cellIndex + home * 4);
        int end = cells + data.getInt(cellIndex + home * 4 + 4);
        while (at < end) {
            int line = at;
            int points = data.get(at + 9) & 0xFF;
            at += LINE_HEADER;
            for (int i = 1; i < points; i++) {
                int to = at + i * 4;
                if (data.getShort(to) == data.getShort(segment.end) + lat
                        && data.getShort(to + 2) == data.getShort(segment.end + 2) + lon
                        && data.getShort(to - 4) == data.getShort(segment.end - 4) + lat
                        && data.getShort(to - 2) == data.getShort(segment.end - 2) + lon) {
                    segment.cell = home;
                    segment.line = line;
                    segment.end = to;
                    return;
                }
            }
            at += points * 4;
        }
    }

    /** @param city leer zählt die ganze Karte */
    boolean isIn(int line, String city) {
        return text(data.getShort(line + 4) & 0xFFFF).startsWith(city);
    }

    /** Länge aller Straßen einer Stadt. Geht durch die ganze Karte, also nur im Hintergrund. */
    double metersIn(String city) {
        Map<Integer, Boolean> places = new HashMap<>();
        double sum = 0;
        for (int cell = 0; cell < rows * columns; cell++) {
            int at = cells + data.getInt(cellIndex + cell * 4);
            int end = cells + data.getInt(cellIndex + cell * 4 + 4);
            double metersLon = METERS * Math.cos(Math.toRadians((originLat + cell / columns * cellLat) / 1e5));
            while (at < end) {
                int points = data.get(at + 9) & 0xFF;
                int place = data.getShort(at + 4) & 0xFFFF;
                Boolean inside = places.get(place);
                if (inside == null) {
                    inside = isIn(at, city);
                    places.put(place, inside);
                }
                at += LINE_HEADER;
                for (int i = 1; inside && i < points; i++) {
                    int to = at + i * 4;
                    if (homeCell(cell, to) == cell) {
                        sum += Math.hypot((data.getShort(to) - data.getShort(to - 4)) * METERS,
                                (data.getShort(to + 2) - data.getShort(to - 2)) * metersLon);
                    }
                }
                at += points * 4;
            }
        }
        return sum;
    }
}
