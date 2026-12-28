import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.function.Consumer;
import java.util.zip.Inflater;

/**
 * Macht aus OpenStreetMap-Daten (.osm.pbf) die kleine Straßenkarte der App. Ohne weitere Werkzeuge, meist über {@code scripts/map.sh}:
 * java -Xmx3g scripts/RoadMap.java daten.osm.pbf JJJJMMTT strassen.bin [fahrten.csv]
 *
 * <p>Die mitgelieferte Demo-Karte ist frei erfunden, sie zeigt keinen echten Ort:
 * java scripts/RoadMap.java demo app/src/main/assets/strassen.bin app/src/test/resources/fahrten.csv
 *
 * <p>fahrten.csv enthält zufällige Fahrten über die Straßen der Karte für die Tests. Das Dateiformat
 * beschreibt StreetMap.java.
 */
public class RoadMap {
    static final int CELL_LAT = 1000, CELL_LON = 1500; // in 1e-5 Grad, etwa 1,1 × 1,0 km
    static final Set<String> ROADS = Set.of("motorway", "trunk", "primary", "secondary", "tertiary",
            "unclassified", "residential", "living_street", "road", "motorway_link", "trunk_link",
            "primary_link", "secondary_link", "tertiary_link");

    static class Way {
        long id;
        String label, number, type;
        boolean oneway;
        /** Tempolimit in Zeichenrichtung und dagegen, siehe {@link #limit}. */
        String limit, limitBack;
        long[] refs;
        int[] lat, lon;
    }

    /** Gemeinde oder Stadtbezirk. */
    static class Area {
        String name;
        int level;
        List<Long> members = new ArrayList<>();
        List<Way> border = new ArrayList<>();
        int south = Integer.MAX_VALUE, north = Integer.MIN_VALUE, west = south, east = north;

        /** Gerade-ungerade-Regel über alle Grenzstücke, Löcher zählen damit richtig. */
        boolean contains(int lat, int lon) {
            if (lat < south || lat > north || lon < west || lon > east) return false;
            boolean in = false;
            for (Way w : border) for (int i = 1; i < w.lat.length; i++) {
                if (w.lat[i] > lat != w.lat[i - 1] > lat
                        && lon < w.lon[i - 1] + (double) (w.lon[i] - w.lon[i - 1]) * (lat - w.lat[i - 1]) / (w.lat[i] - w.lat[i - 1])) in = !in;
            }
            return in;
        }
    }

    /** Liest Protobuf-Felder. */
    static class Pb {
        final byte[] b;
        int p;
        final int end;
        int field, type;
        long value;
        int start, length;

        Pb(byte[] b, int p, int end) { this.b = b; this.p = p; this.end = end; }
        Pb(byte[] b) { this(b, 0, b.length); }

        long varint() {
            long r = 0;
            for (int s = 0; ; s += 7) {
                byte x = b[p++];
                r |= (long) (x & 127) << s;
                if (x >= 0) return r;
            }
        }
        long zigzag() { long v = varint(); return v >>> 1 ^ -(v & 1); }
        boolean next() {
            if (p >= end) return false;
            int tag = (int) varint();
            field = tag >>> 3;
            type = tag & 7;
            if (type == 0) value = varint();
            else if (type == 2) { length = (int) varint(); start = p; p += length; }
            else if (type == 5) p += 4;
            else if (type == 1) p += 8;
            else throw new IllegalStateException("Feldtyp " + type);
            return true;
        }
        Pb sub() { return new Pb(b, start, start + length); }
    }

    static void blocks(Path file, Consumer<byte[]> each) throws Exception {
        try (DataInputStream in = new DataInputStream(new BufferedInputStream(Files.newInputStream(file), 1 << 20))) {
            while (true) {
                int n;
                try { n = in.readInt(); } catch (EOFException e) { return; }
                Pb head = new Pb(in.readNBytes(n));
                String kind = "";
                int size = 0;
                while (head.next()) {
                    if (head.field == 1) kind = new String(head.b, head.start, head.length);
                    if (head.field == 3) size = (int) head.value;
                }
                Pb blob = new Pb(in.readNBytes(size));
                byte[] data = null;
                int raw = 0;
                while (blob.next()) {
                    if (blob.field == 1) data = Arrays.copyOfRange(blob.b, blob.start, blob.start + blob.length);
                    if (blob.field == 2) raw = (int) blob.value;
                    if (blob.field == 3) {
                        Inflater inflater = new Inflater();
                        inflater.setInput(blob.b, blob.start, blob.length);
                        data = new byte[raw];
                        for (int at = 0; at < raw; ) at += inflater.inflate(data, at, raw - at);
                        inflater.end();
                    }
                }
                if (data == null) throw new IOException("Unbekannte Komprimierung");
                if (kind.equals("OSMData")) each.accept(data);
            }
        }
    }

    static void readAreas(byte[] data, List<Area> areas) {
        Pb block = new Pb(data);
        List<String> strings = new ArrayList<>();
        List<Pb> groups = new ArrayList<>();
        while (block.next()) {
            if (block.field == 1) {
                for (Pb s = block.sub(); s.next(); ) strings.add(new String(s.b, s.start, s.length, StandardCharsets.UTF_8));
            } else if (block.field == 2) groups.add(block.sub());
        }
        for (Pb group : groups) while (group.next()) {
            if (group.field != 4) continue;
            List<String> keys = new ArrayList<>(), values = new ArrayList<>();
            Area area = new Area();
            List<Long> members = new ArrayList<>();
            for (Pb w = group.sub(); w.next(); ) {
                if (w.field == 2) for (Pb k = w.sub(); k.p < k.end; ) keys.add(strings.get((int) k.varint()));
                if (w.field == 3) for (Pb k = w.sub(); k.p < k.end; ) values.add(strings.get((int) k.varint()));
                long id = 0;
                if (w.field == 9) for (Pb k = w.sub(); k.p < k.end; ) members.add(id += k.zigzag());
                int n = 0;
                if (w.field == 10) for (Pb k = w.sub(); k.p < k.end; n++) if (k.varint() == 1) area.members.add(members.get(n));
            }
            Map<String, String> tags = new HashMap<>();
            for (int i = 0; i < keys.size(); i++) tags.put(keys.get(i), values.get(i));
            String level = tags.getOrDefault("admin_level", "");
            area.name = tags.getOrDefault("name", "");
            // Stufe 6 ist ein Kreis oder eine kreisfreie Stadt, 8 eine Gemeinde, 9 ein Stadtbezirk.
            if ("administrative".equals(tags.get("boundary")) && level.matches("[689]") && !area.name.isEmpty()
                    && !(level.equals("6") && area.name.matches(".*[Kk]reis.*|Region .*|Landkreis.*"))) {
                area.level = Integer.parseInt(level);
                areas.add(area);
            }
        }
    }

    static String place(List<Area> areas, int lat, int lon) {
        String town = "", district = "";
        boolean city = false; // Stadtbezirke nur in der Großstadt
        for (Area a : areas) if (a.contains(lat, lon)) {
            if (a.level == 9) district = a.name; else { town = a.name; city = a.level == 6; }
        }
        return !city || district.isEmpty() || district.equals(town) ? town : town + " · " + district;
    }

    static void readWays(byte[] data, List<Way> ways, Map<Long, Way> borders) {
        Pb block = new Pb(data);
        List<String> strings = new ArrayList<>();
        List<Pb> groups = new ArrayList<>();
        while (block.next()) {
            if (block.field == 1) {
                for (Pb s = block.sub(); s.next(); ) strings.add(new String(s.b, s.start, s.length, StandardCharsets.UTF_8));
            } else if (block.field == 2) groups.add(block.sub());
        }
        for (Pb group : groups) while (group.next()) {
            if (group.field != 3) continue;
            List<String> keys = new ArrayList<>(), values = new ArrayList<>();
            long[] refs = {};
            long wayId = 0;
            for (Pb w = group.sub(); w.next(); ) {
                if (w.field == 1) wayId = w.value;
                if (w.field == 2) for (Pb k = w.sub(); k.p < k.end; ) keys.add(strings.get((int) k.varint()));
                if (w.field == 3) for (Pb k = w.sub(); k.p < k.end; ) values.add(strings.get((int) k.varint()));
                if (w.field == 8) {
                    long[] r = new long[w.length];
                    int n = 0;
                    long id = 0;
                    for (Pb k = w.sub(); k.p < k.end; ) r[n++] = id += k.zigzag();
                    refs = Arrays.copyOf(r, n);
                }
            }
            Map<String, String> tags = new HashMap<>();
            for (int i = 0; i < keys.size(); i++) tags.put(keys.get(i), values.get(i));
            if (borders.containsKey(wayId)) borders.get(wayId).refs = refs.clone();
            String type = tags.getOrDefault("highway", "");
            boolean namedService = type.equals("service") && tags.containsKey("name");
            if (!ROADS.contains(type) && !namedService || "yes".equals(tags.get("area")) || refs.length < 2) continue;
            Way way = new Way();
            way.type = type;
            way.label = label(type, tags.getOrDefault("name", ""), tags.getOrDefault("ref", ""));
            // Nur Autobahn- und Bundesstraßennummern stehen auf Schildern.
            java.util.regex.Matcher m = java.util.regex.Pattern.compile("\\b[AB] ?\\d+\\b").matcher(tags.getOrDefault("ref", ""));
            way.number = m.find() ? m.group().replaceFirst("(?<=[AB])(?=\\d)", " ") : "";
            way.limit = limit(tags, "forward");
            way.limitBack = limit(tags, "backward");
            String oneway = tags.getOrDefault("oneway", "");
            way.oneway = oneway.equals("yes") || oneway.equals("1") || oneway.equals("-1")
                    || !oneway.equals("no") && (type.equals("motorway") || "roundabout".equals(tags.get("junction")));
            if (oneway.equals("-1")) way.limit = way.limitBack;
            if (oneway.equals("-1")) for (int i = 0, k = refs.length - 1; i < k; i++, k--) {
                long t = refs[i]; refs[i] = refs[k]; refs[k] = t;
            }
            way.refs = refs;
            ways.add(way);
        }
    }

    /** Auf der Autobahn zählt die Nummer, sonst der Name; ohne Namen die Nummer. Kreis- und kleinere Nummern bleiben. */
    static String label(String type, String name, String ref) {
        ref = ref.replaceAll("\\s*;\\s*", " / ");
        return type.equals("motorway") && !ref.isEmpty() || name.isEmpty() ? ref : name.replaceAll("\\s*;\\s*", " / ");
    }

    /**
     * "Limit;anderes Limit;Wochentage;von;bis" mit Minuten seit Mitternacht. 0 = unbekannt, 255 = unbegrenzt.
     * Lieber unbekannt als geraten: Ohne Eintrag oder mit unklarer Bedingung bleibt das Limit leer.
     */
    static String limit(Map<String, String> tags, String direction) {
        String unknown = "0;0;0;0;0";
        String value = tags.getOrDefault("maxspeed:" + direction, tags.getOrDefault("maxspeed", ""));
        if (value.isEmpty()) value = tags.getOrDefault("maxspeed:type", tags.getOrDefault("source:maxspeed", ""));
        int base = value.matches("\\d+") ? Integer.parseInt(value) : switch (value) {
            case "none", "DE:motorway" -> 255;
            case "DE:urban" -> 50;
            case "DE:rural" -> 100;
            case "DE:zone30", "DE:zone:30" -> 30;
            default -> 0;
        };
        if (base < 10 || base > 130 && base != 255 || tags.containsKey("maxspeed:variable")) return unknown;
        String plain = base + ";0;0;0;0";
        String rule = tags.getOrDefault("maxspeed:" + direction + ":conditional", tags.getOrDefault("maxspeed:conditional", ""));
        // Nässe, Gewicht und Gefahrgut gelten nicht allgemein.
        if (rule.isEmpty() || rule.matches("(?i).*(wet|hazmat|weight|snow|winter|trailer|hgv|motorcycle).*")) return plain;
        var m = java.util.regex.Pattern.compile("(\\d+|none) ?@ ?\\(?(?:(Mo|Tu|We|Th|Fr|Sa|Su)(?: ?- ?(Mo|Tu|We|Th|Fr|Sa|Su))?(?: AND)?,? )?(\\d?\\d):(\\d\\d) ?- ?(\\d?\\d):(\\d\\d)\\)?").matcher(rule.trim());
        if (!m.matches()) return unknown;
        List<String> week = List.of("Mo", "Tu", "We", "Th", "Fr", "Sa", "Su");
        int days = 127;
        if (m.group(2) != null) {
            days = 0;
            int last = week.indexOf(m.group(3) == null ? m.group(2) : m.group(3));
            for (int d = week.indexOf(m.group(2)); ; d = (d + 1) % 7) { days |= 1 << d; if (d == last) break; }
        }
        int other = m.group(1).equals("none") ? 255 : Integer.parseInt(m.group(1));
        return base + ";" + other + ";" + days + ";" + (Integer.parseInt(m.group(4)) * 60 + Integer.parseInt(m.group(5)))
                + ";" + (Integer.parseInt(m.group(6)) * 60 + Integer.parseInt(m.group(7)));
    }

    static void readNodes(byte[] data, long[] ids, int[] lat, int[] lon) {
        Pb block = new Pb(data);
        long granularity = 100, latOffset = 0, lonOffset = 0;
        List<Pb> groups = new ArrayList<>();
        while (block.next()) {
            if (block.field == 2) groups.add(block.sub());
            if (block.field == 17) granularity = block.value;
            if (block.field == 19) latOffset = block.value;
            if (block.field == 20) lonOffset = block.value;
        }
        for (Pb group : groups) while (group.next()) {
            if (group.field == 1) throw new IllegalStateException("Einzelne Knoten nicht unterstützt");
            if (group.field != 2) continue;
            Pb id = null, la = null, lo = null;
            for (Pb d = group.sub(); d.next(); ) {
                if (d.field == 1) id = d.sub();
                if (d.field == 8) la = d.sub();
                if (d.field == 9) lo = d.sub();
            }
            long i = 0, a = 0, o = 0;
            while (id.p < id.end) {
                i += id.zigzag(); a += la.zigzag(); o += lo.zigzag();
                int at = Arrays.binarySearch(ids, i);
                if (at >= 0) {
                    lat[at] = (int) Math.round((latOffset + granularity * a) / 1e4);
                    lon[at] = (int) Math.round((lonOffset + granularity * o) / 1e4);
                }
            }
        }
    }

    public static void main(String[] args) throws Exception {
        List<Way> ways = new ArrayList<>();
        if (args[0].equals("demo")) {
            List<Area> places = new ArrayList<>();
            new Demo().build(ways, places);
            write(ways, places, 19700101, Path.of(args[1]));
            if (args.length > 2) Files.writeString(Path.of(args[2]), drives(ways, places));
            return;
        }
        Path file = Path.of(args[0]);
        List<Area> areas = new ArrayList<>();
        blocks(file, data -> readAreas(data, areas));
        Map<Long, Way> borders = new HashMap<>();
        for (Area a : areas) for (long id : a.members) a.border.add(borders.computeIfAbsent(id, k -> new Way()));
        blocks(file, data -> readWays(data, ways, borders));
        borders.values().forEach(w -> { if (w.refs == null) w.refs = new long[0]; });
        List<Way> all = new ArrayList<>(ways);
        all.addAll(borders.values());
        long[] ids = all.stream().flatMapToLong(w -> Arrays.stream(w.refs)).sorted().distinct().toArray();
        int[] lat = new int[ids.length], lon = new int[ids.length];
        blocks(file, data -> readNodes(data, ids, lat, lon));
        // Knoten außerhalb des Ausschnitts fehlen in den Daten.
        for (Way w : all) {
            int n = 0;
            long[] refs = new long[w.refs.length];
            w.lat = new int[refs.length];
            w.lon = new int[refs.length];
            for (long ref : w.refs) {
                int at = Arrays.binarySearch(ids, ref);
                if (lat[at] != 0) { refs[n] = ref; w.lat[n] = lat[at]; w.lon[n++] = lon[at]; }
            }
            w.refs = Arrays.copyOf(refs, n);
            w.lat = Arrays.copyOf(w.lat, n);
            w.lon = Arrays.copyOf(w.lon, n);
        }
        ways.removeIf(w -> w.refs.length < 2);
        for (Area a : areas) for (Way w : a.border) {
            for (int v : w.lat) { a.south = Math.min(a.south, v); a.north = Math.max(a.north, v); }
            for (int v : w.lon) { a.west = Math.min(a.west, v); a.east = Math.max(a.east, v); }
        }
        write(ways, areas, Integer.parseInt(args[1]), Path.of(args[2]));
        if (args.length > 3) Files.writeString(Path.of(args[3]), drives(ways, areas));
    }

    static void write(List<Way> ways, List<Area> areas, int date, Path target) throws IOException {
        int minLat = Integer.MAX_VALUE, minLon = minLat, maxLat = Integer.MIN_VALUE, maxLon = maxLat;
        TreeSet<String> labels = new TreeSet<>(), limits = new TreeSet<>();
        for (Way w : ways) {
            labels.add(w.label);
            labels.add(w.number);
            limits.add(w.limit);
            limits.add(w.limitBack);
            for (int v : w.lat) { minLat = Math.min(minLat, v); maxLat = Math.max(maxLat, v); }
            for (int v : w.lon) { minLon = Math.min(minLon, v); maxLon = Math.max(maxLon, v); }
        }
        labels.add("");
        for (Area a : areas) for (Area b : areas) { labels.add(a.name); if (b.level == 9 && a.level == 6 && b.south >= a.south && b.north <= a.north && b.west >= a.west && b.east <= a.east) labels.add(a.name + " · " + b.name); }
        List<String> names = new ArrayList<>(labels); // "" steht an erster Stelle
        if (names.size() > 65535) throw new IllegalStateException("Zu viele Namen");
        List<String> rules = new ArrayList<>(limits);
        if (rules.size() > 255) throw new IllegalStateException("Zu viele Tempolimits");
        Packer packer = (cells, cell, cols, line, w) -> {
            if (cells[cell] == null) cells[cell] = new ByteArrayOutputStream();
            ByteArrayOutputStream out = cells[cell];
            int middle = line.get(line.size() / 2), before = line.get(line.size() / 2 - 1);
            String place = place(areas, (w.lat[middle] + w.lat[before]) / 2, (w.lon[middle] + w.lon[before]) / 2);
            short16(out, Collections.binarySearch(names, w.label));
            short16(out, Collections.binarySearch(names, w.number));
            short16(out, Collections.binarySearch(names, place));
            out.write(Collections.binarySearch(rules, w.limit));
            out.write(Collections.binarySearch(rules, w.limitBack));
            out.write(w.oneway ? 1 : 0);
            out.write(line.size());
        };
        int rows = (maxLat - minLat) / CELL_LAT + 1, cols = (maxLon - minLon) / CELL_LON + 1;
        ByteArrayOutputStream[] cells = new ByteArrayOutputStream[rows * cols];
        int points = 0;
        for (Way w : ways) {
            int[] keep = simplify(w);
            points += keep.length;
            Map<Integer, List<Integer>> open = new HashMap<>(); // Zelle → laufender Linienzug
            for (int i = 1; i < keep.length; i++) {
                int a = keep[i - 1], b = keep[i];
                Map<Integer, List<Integer>> now = new HashMap<>();
                for (int r = (Math.min(w.lat[a], w.lat[b]) - minLat) / CELL_LAT; r <= (Math.max(w.lat[a], w.lat[b]) - minLat) / CELL_LAT; r++)
                    for (int c = (Math.min(w.lon[a], w.lon[b]) - minLon) / CELL_LON; c <= (Math.max(w.lon[a], w.lon[b]) - minLon) / CELL_LON; c++) {
                        int cell = r * cols + c;
                        List<Integer> line = open.remove(cell);
                        if (line != null && line.size() >= 250) { put(cells, cell, cols, line, w, packer, minLat, minLon); line = null; }
                        if (line == null) line = new ArrayList<>(List.of(a));
                        line.add(b);
                        now.put(cell, line);
                    }
                for (var e : open.entrySet()) put(cells, e.getKey(), cols, e.getValue(), w, packer, minLat, minLon);
                open = now;
            }
            for (var e : open.entrySet()) put(cells, e.getKey(), cols, e.getValue(), w, packer, minLat, minLon);
        }
        ByteArrayOutputStream text = new ByteArrayOutputStream();
        int[] textOffsets = new int[names.size() + 1];
        for (int i = 0; i < names.size(); i++) {
            text.write(names.get(i).getBytes(StandardCharsets.UTF_8));
            textOffsets[i + 1] = text.size();
        }
        try (DataOutputStream out = new DataOutputStream(new BufferedOutputStream(Files.newOutputStream(target)))) {
            for (int v : new int[]{0x53444B32, date, minLat, minLon, CELL_LAT, CELL_LON, rows, cols, names.size(), rules.size()}) out.writeInt(v);
            for (int v : textOffsets) out.writeInt(v);
            int at = 0;
            for (ByteArrayOutputStream cell : cells) { out.writeInt(at); at += cell == null ? 0 : cell.size(); }
            out.writeInt(at);
            for (String rule : rules) {
                String[] v = rule.split(";");
                for (int i = 0; i < 3; i++) out.writeByte(Integer.parseInt(v[i]));
                out.writeByte(0);
                out.writeShort(Integer.parseInt(v[3]));
                out.writeShort(Integer.parseInt(v[4]));
            }
            text.writeTo(out);
            for (ByteArrayOutputStream cell : cells) if (cell != null) cell.writeTo(out);
        }
        System.out.printf("%d Straßenstücke, %d Texte, %d Limit-Regeln, %d Punkte, %d × %d Zellen, %.1f MB%n",
                ways.size(), names.size() - 1, rules.size(), points, rows, cols, Files.size(target) / 1e6);
    }

    /** Schreibt den Kopf eines Linienzugs. */
    interface Packer { void head(ByteArrayOutputStream[] cells, int cell, int cols, List<Integer> line, Way w); }

    static void put(ByteArrayOutputStream[] cells, int cell, int cols, List<Integer> line, Way w, Packer packer, int minLat, int minLon) {
        packer.head(cells, cell, cols, line, w);
        ByteArrayOutputStream out = cells[cell];
        for (int i : line) {
            int y = w.lat[i] - minLat - cell / cols * CELL_LAT, x = w.lon[i] - minLon - cell % cols * CELL_LON;
            if (y != (short) y || x != (short) x) throw new IllegalStateException("Straßenstück zu lang");
            short16(out, y);
            short16(out, x);
        }
    }

    static void short16(ByteArrayOutputStream out, int v) { out.write(v >> 8); out.write(v); }

    /** Lässt Punkte weg, die weniger als 1,5 m neben der Linie liegen. */
    static int[] simplify(Way w) {
        BitSet keep = new BitSet();
        Deque<int[]> stack = new ArrayDeque<>(List.of(new int[]{0, w.lat.length - 1}));
        while (!stack.isEmpty()) {
            int[] s = stack.pop();
            keep.set(s[0]);
            keep.set(s[1]);
            double worst = 1.5;
            int at = -1;
            for (int i = s[0] + 1; i < s[1]; i++) {
                double d = distance(w, i, s[0], s[1]);
                if (d > worst) { worst = d; at = i; }
            }
            if (at >= 0) { stack.push(new int[]{s[0], at}); stack.push(new int[]{at, s[1]}); }
        }
        return keep.stream().toArray();
    }

    static double distance(Way w, int p, int a, int b) {
        double kx = Math.cos(Math.toRadians(w.lat[a] / 1e5)) * 1.1132, ky = 1.1132;
        double bx = (w.lon[b] - w.lon[a]) * kx, by = (w.lat[b] - w.lat[a]) * ky;
        double px = (w.lon[p] - w.lon[a]) * kx, py = (w.lat[p] - w.lat[a]) * ky;
        double l = bx * bx + by * by, t = l == 0 ? 0 : Math.max(0, Math.min(1, (px * bx + py * by) / l));
        return Math.hypot(px - t * bx, py - t * by);
    }

    /** 40 Zufallsfahrten zu je 5 Minuten, ein Wert je Sekunde: Fahrt;Breite;Länge;km/h;Limit;Straße. Limit ? = zeitabhängig. Die Hälfte beginnt in einer Großstadt, falls es eine gibt. */
    static String drives(List<Way> ways, List<Area> areas) {
        boolean anyCity = areas.stream().anyMatch(a -> a.level == 6);
        Map<Long, List<int[]>> at = new HashMap<>();
        for (int w = 0; w < ways.size(); w++)
            for (int i = 0; i < ways.get(w).refs.length; i++) at.computeIfAbsent(ways.get(w).refs[i], k -> new ArrayList<>()).add(new int[]{w, i});
        Random random = new Random(55);
        StringBuilder out = new StringBuilder();
        for (int drive = 0; drive < 40; ) {
            int w = random.nextInt(ways.size()), i = 0, dir = 1;
            Way s = ways.get(w);
            boolean city = areas.stream().anyMatch(a -> a.level == 6 && a.contains(s.lat[0], s.lon[0]));
            if (anyCity && city != (drive < 20)) continue;
            StringBuilder log = new StringBuilder();
            double carry = 0;
            int seconds = 0;
            while (seconds < 300) {
                Way way = ways.get(w);
                int k = i + dir;
                double kx = Math.cos(Math.toRadians(way.lat[i] / 1e5)) * 1.1132;
                double len = Math.hypot((way.lon[k] - way.lon[i]) * kx, (way.lat[k] - way.lat[i]) * 1.1132);
                int kmh = way.type.equals("motorway") ? 110 : way.type.equals("trunk") ? 80 : way.type.equals("residential") || way.type.equals("living_street") || way.type.equals("service") ? 30 : 50;
                double step = kmh / 3.6;
                String[] rule = (dir > 0 ? way.limit : way.limitBack).split(";");
                String truth = rule[1].equals("0") ? rule[0] : "?";
                for (; carry < len && seconds < 300; carry += step, seconds++) {
                    double t = carry / len;
                    log.append(String.format(Locale.ROOT, "%d;%.6f;%.6f;%d;%s;%s%n", drive, (way.lat[i] + t * (way.lat[k] - way.lat[i])) / 1e5, (way.lon[i] + t * (way.lon[k] - way.lon[i])) / 1e5, kmh, truth, way.label));
                }
                carry = Math.max(0, carry - len);
                double inX = (way.lon[k] - way.lon[i]) * kx, inY = (way.lat[k] - way.lat[i]) * 1.1132;
                List<int[]> next = new ArrayList<>();
                List<Double> weight = new ArrayList<>();
                double sum = 0;
                for (int[] o : at.get(way.refs[k])) for (int d = -1; d <= 1; d += 2) {
                    Way n = ways.get(o[0]);
                    int to = o[1] + d;
                    if (to < 0 || to >= n.refs.length || d < 0 && n.oneway || n.refs[to] == way.refs[i]) continue;
                    double x = (n.lon[to] - n.lon[o[1]]) * kx, y = (n.lat[to] - n.lat[o[1]]) * 1.1132;
                    double cos = (x * inX + y * inY) / (Math.hypot(x, y) * Math.hypot(inX, inY) + 1e-9);
                    if (cos < -.8) continue;
                    double g = .15 + Math.max(0, cos);
                    next.add(new int[]{o[0], o[1], d});
                    weight.add(g);
                    sum += g;
                }
                if (next.isEmpty()) break;
                double pick = random.nextDouble() * sum;
                int n = 0;
                while (n < next.size() - 1 && (pick -= weight.get(n)) > 0) n++;
                w = next.get(n)[0]; i = next.get(n)[1]; dir = next.get(n)[2];
            }
            if (seconds == 300) { out.append(log); drive++; }
        }
        return out.toString();
    }

    /**
     * Null Island: eine erfundene Insel im Golf von Guinea, nahe 0° Breite und 0° Länge. Alle Straßen liegen auf einem
     * verbogenen Gitter mit 200 m Abstand; jede achte Linie ist eine Hauptstraße.
     */
    static class Demo {
        static final int STEP = 200, MAIN = 8, SIZE = 52, MIDDLE = 12000;
        static final String[] PEOPLE = {"Lovelace", "Hopper", "Turing", "Zuse", "Shannon", "Noether", "Lamarr", "Dijkstra", "Ritchie", "Babbage",
                "Boole", "Bertha Benz", "Hollerith", "Euler", "Gauss", "Leibniz", "Engelbart", "Naur", "Backus", "McCarthy", "Hamming", "Huffman",
                "Nyquist", "Hertz", "Marconi", "Volta", "Ampere", "Ohm", "Faraday", "Maxwell", "Curie", "Herschel", "Somerville", "Germain", "Kovalevskaya", "Meitner"};
        static final String[] KINDS = {"Street", "Lane", "Road", "Row", "Way", "Close"};
        /** Gitterpunkt und Radius in Schritten. */
        static final Object[][] VILLAGES = {{"Big Endian", 24, 16, 4.6}, {"Little Endian", 24, -8, 3.6}, {"Overflow", -24, 8, 4.6},
                {"Checksum", -16, -16, 3.8}, {"Lost Packet", 8, -24, 4.2}, {"Semicolon", -8, 24, 3.4}};
        static final double TOWN = 13.5;
        private long next = 1_000_000;

        /** Immer gleiche Zufallszahl zwischen 0 und 1. */
        static double chance(int a, int b, int c) {
            long h = a * 73856093L ^ b * 19349663L ^ c * 83492791L;
            return new Random(h * 2654435761L).nextDouble();
        }

        /** Verbogenes Gitter in Metern um die Mitte der Insel. */
        static double[] at(double u, double v) {
            double x = u * STEP, y = v * STEP;
            double px = x + 420 * Math.sin(y / 1700 + .6) + 190 * Math.sin(y / 640 + x / 1500), py = y + 360 * Math.sin(x / 1900 - .4) + 170 * Math.sin(x / 700 - y / 1300);
            double c = Math.cos(.32), s = Math.sin(.32);
            return new double[]{px * c - py * s, px * s + py * c};
        }

        static boolean onLand(double u, double v) {
            double[] p = at(u, v);
            double angle = Math.atan2(p[1], p[0]);
            return Math.hypot(p[0], p[1]) < 7600 * (1 + .17 * Math.sin(2 * angle + .7) + .10 * Math.sin(3 * angle - 1) + .05 * Math.sin(7 * angle));
        }

        static boolean inTown(double u, double v) { return Math.hypot(u, v) < TOWN * (1 + .12 * Math.sin(3 * Math.atan2(v, u))); }

        static boolean inVillage(double u, double v) {
            for (Object[] w : VILLAGES) if (Math.hypot(u - (int) w[1], v - (int) w[2]) < (double) w[3]) return true;
            return false;
        }

        static long node(int i, int j) { return (i + 200) * 1000L + j + 200; }

        static void set(Way w, int index, long ref, double[] meters) {
            w.refs[index] = ref;
            w.lat[index] = MIDDLE + (int) Math.round(meters[1] / 1.1132);
            w.lon[index] = MIDDLE + (int) Math.round(meters[0] / 1.1132);
        }

        static Way way(String type, String label, String number, String limit, boolean oneway, int points) {
            Way w = new Way();
            w.type = type; w.label = label; w.number = number; w.limit = w.limitBack = limit; w.oneway = oneway;
            w.refs = new long[points]; w.lat = new int[points]; w.lon = new int[points];
            return w;
        }

        void build(List<Way> ways, List<Area> areas) {
            for (int line = -SIZE; line <= SIZE; line++) for (int cell = -SIZE / MAIN - 1; cell <= SIZE / MAIN; cell++) {
                street(ways, line, cell, true);
                street(ways, line, cell, false);
            }
            motorway(ways, 1);
            motorway(ways, -1);
            area(areas, "Null Island", 6, 0, 0, TOWN + 2, 0, 360);
            area(areas, "Old Town", 9, 0, 0, TOWN + 1.9, 10, 190);
            area(areas, "Harbour", 9, 0, 0, TOWN + 1.9, 190, 370);
            for (Object[] v : VILLAGES) area(areas, (String) v[0], 8, (int) v[1], (int) v[2], (double) v[3] + 2, 0, 360);
        }

        /** Alle Stücke einer Gitterlinie zwischen zwei Hauptstraßen. */
        void street(List<Way> ways, int line, int cell, boolean along) {
            boolean main = Math.floorMod(line, MAIN) == 0;
            String person = PEOPLE[(int) (chance(line, main ? 0 : cell, along ? 1 : 2) * PEOPLE.length)];
            List<Integer> run = new ArrayList<>();
            boolean runTown = false;
            for (int k = cell * MAIN; k <= (cell + 1) * MAIN; k++) {
                double u = along ? k + .5 : line, v = along ? line : k + .5;
                boolean built = inTown(u, v) || inVillage(u, v);
                boolean exists = k < (cell + 1) * MAIN && onLand(along ? k : line, along ? line : k) && onLand(along ? k + 1 : line, along ? line : k + 1)
                        && (main ? inTown(u, v) || line == 0 || chance(line, cell, along ? 3 : 4) > .16
                        : built && chance(line, k, along ? 5 : 6) > .14 && (line % 2 == 0 || Math.hypot(u, v) < 9));
                if (!run.isEmpty() && (!exists || built != runTown)) {
                    add(ways, line, run, along, main, runTown, person, cell);
                    run.clear();
                }
                if (exists) { if (run.isEmpty()) { run.add(k); runTown = built; } run.add(k + 1); }
            }
        }

        private void add(List<Way> ways, int line, List<Integer> run, boolean along, boolean main, boolean built, String person, int cell) {
            String number = main && line == 0 ? along ? "B 8" : "B 64" : "";
            String name = main ? person + " Avenue" : person + " " + KINDS[(int) (chance(cell, line, 9) * KINDS.length)];
            String label = built ? name : number.isEmpty() ? "L " + (100 + Math.abs(line) * 3 + (along ? 1 : 2)) : number;
            boolean school = main && line != 0 && built && chance(line, cell, 11) > .82;
            String limit = school ? "50;30;31;420;1020" : (!built ? number.isEmpty() ? chance(line, cell, 12) > .5 ? 70 : 100 : 100
                    : main ? 50 : chance(line / 3, cell, 13) > .35 ? 30 : 50) + ";0;0;0;0";
            boolean oneway = !main && chance(line, cell, 14) > .92;
            Way w = way(main ? number.isEmpty() ? "secondary" : "primary" : "residential", label, number, limit, oneway, (run.size() - 1) * 3 + 1);
            int n = 0;
            for (int i = 0; i < run.size(); i++) {
                int k = run.get(i);
                set(w, n++, along ? node(k, line) : node(line, k), along ? at(k, line) : at(line, k));
                for (int part = 1; part < 3 && i + 1 < run.size(); part++) set(w, n++, next++, along ? at(k + part / 3.0, line) : at(line, k + part / 3.0));
            }
            ways.add(w);
        }

        static double[] lane(double u, int side) { return at(u, 19.5 + 1.6 * Math.sin(u / 9) - side * .075); }

        /** Eine Fahrtrichtung der Autobahn mit drei Anschlussstellen. side 1 führt nach Osten, -1 nach Westen. */
        void motorway(List<Way> ways, int side) {
            List<Integer> places = new ArrayList<>();
            for (int k = -SIZE * 2; k <= SIZE * 2; k++) if (onLand(k / 2.0, 19.5)) places.add(k * side);
            Collections.sort(places);
            Way road = way("motorway", "A 0", "A 0", "130;0;0;0;0", true, places.size());
            Map<Integer, Long> ids = new HashMap<>();
            for (int i = 0; i < places.size(); i++) {
                int k = places.get(i) * side;
                ids.put(k, next);
                set(road, i, next++, lane(k / 2.0, side));
            }
            ways.add(road);
            for (int u = -16; u <= 16; u += 16) for (int kind = -1; kind <= 1; kind += 2) {
                int k = u * 2 + kind * side * 3; // -1 Ausfahrt davor, 1 Auffahrt danach
                if (!ids.containsKey(k)) continue;
                Way ramp = way("motorway_link", "", "", "0;0;0;0;0", true, 3);
                double[] a = lane(k / 2.0, side), b = at(u, 16), c = {(a[0] + b[0]) / 2 + 40 * kind, (a[1] + b[1]) / 2};
                set(ramp, kind < 0 ? 0 : 2, ids.get(k), a);
                set(ramp, 1, next++, c);
                set(ramp, kind < 0 ? 2 : 0, node(u, 16), b);
                ways.add(ramp);
            }
        }

        static void area(List<Area> areas, String name, int level, int u, int v, double radius, int from, int to) {
            Area a = new Area();
            a.name = name;
            a.level = level;
            boolean whole = to - from == 360;
            Way border = way("", "", "", "", false, (to - from) / 10 + (whole ? 1 : 2));
            for (int i = 0; i < border.lat.length; i++) {
                double angle = Math.toRadians(from + i * 10);
                boolean close = !whole && i == border.lat.length - 1;
                double t = close ? Math.toRadians(from) : angle;
                set(border, i, 0, at(u + Math.cos(t) * radius, v + Math.sin(t) * radius));
                a.south = Math.min(a.south, border.lat[i]); a.north = Math.max(a.north, border.lat[i]);
                a.west = Math.min(a.west, border.lon[i]); a.east = Math.max(a.east, border.lon[i]);
            }
            a.border.add(border);
            areas.add(a);
        }
    }
}
