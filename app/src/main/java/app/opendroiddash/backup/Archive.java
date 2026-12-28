package app.opendroiddash.backup;

import java.io.BufferedInputStream;
import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.util.Arrays;
import java.util.Enumeration;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipOutputStream;

/**
 * Sicherung als ZIP-Datei: Fahrten, Tankbuch, gefahrene Straßen, Senderlogos und Einstellungen. Gelesen und
 * geschrieben werden nur die hier genannten Dateien. Ohne Android-Abhängigkeit, damit testbar.
 */
final class Archive {
    static final String FUEL = "tankbuch.csv";
    static final String TRIPS = "fahrten";
    static final String TRIP_LOG = TRIPS + "/uebersicht.txt";
    static final String TRIP_SUFFIX = ".fahrt";
    static final String ROADS = "strassen.gefahren";
    private static final String LOGOS = "logos";
    private static final List<String> FILES = Arrays.asList(FUEL, ROADS, "musikliste.txt");
    private static final List<String> FOLDERS = Arrays.asList(TRIPS, LOGOS);
    /** Ohne Absturzprotokoll und ohne das, was sich neu berechnen lässt. */
    static final List<String> SETTINGS = Arrays.asList("style", "start", "car", "radio", "sprint", "music", "map",
            "phone", "assignment", "roads", "sound");

    private static final String DATA_PREFIX = "daten/";
    private static final String SETTINGS_PREFIX = "einstellungen/";
    private static final String INFO = "opendroiddash-backup.txt";
    private static final long MAX_BYTES = 200L * 1024 * 1024;

    /** Was eine Sicherung enthält, steht in ihr auch als lesbarer Text. */
    static final class Info {
        long time;
        int trips;
        int refuels;

        private String write() {
            return "zeit=" + time + "\nfahrten=" + trips + "\ntankfuellungen=" + refuels + "\n";
        }

        private static Info read(BufferedReader in) throws IOException {
            Info info = new Info();
            for (String line = in.readLine(); line != null; line = in.readLine()) {
                String[] parts = line.split("=");
                if (parts.length == 2 && parts[1].matches("\\d{1,18}")) {
                    long value = Long.parseLong(parts[1]);
                    if (parts[0].equals("zeit")) {
                        info.time = value;
                    } else if (parts[0].equals("fahrten")) {
                        info.trips = (int) value;
                    } else if (parts[0].equals("tankfuellungen")) {
                        info.refuels = (int) value;
                    }
                }
            }
            return info;
        }
    }

    private Archive() {
    }

    /** Zählt, was gesichert würde. */
    static Info info(File data, long time) {
        Info info = new Info();
        info.time = time;
        info.trips = lines(new File(data, TRIP_LOG));
        // Die neueste Fahrt steht erst nach der nächsten in der Übersicht.
        long newest = newestTrip(new File(data, TRIPS));
        if (newest > 0 && !byKey(new File(data, TRIP_LOG)).containsKey(newest)) {
            info.trips++;
        }
        info.refuels = lines(new File(data, FUEL));
        return info;
    }

    private static int lines(File file) {
        return byKey(file).size();
    }

    static void write(File data, File settings, long time, OutputStream target) throws IOException {
        ZipOutputStream zip = new ZipOutputStream(target);
        zip.putNextEntry(new ZipEntry(INFO));
        zip.write(info(data, time).write().getBytes("UTF-8"));
        zip.closeEntry();
        for (String name : FILES) {
            add(zip, DATA_PREFIX + name, new File(data, name));
        }
        for (String folder : FOLDERS) {
            String[] names = new File(data, folder).list();
            for (String name : names == null ? new String[0] : names) {
                if (target(DATA_PREFIX + folder + "/" + name) != null) {
                    add(zip, DATA_PREFIX + folder + "/" + name, new File(data, folder + "/" + name));
                }
            }
        }
        for (String name : SETTINGS) {
            add(zip, SETTINGS_PREFIX + name + ".xml", new File(settings, name + ".xml"));
        }
        zip.finish();
        zip.flush();
    }

    private static void add(ZipOutputStream zip, String name, File file) throws IOException {
        if (!file.isFile()) {
            return;
        }
        try (InputStream in = new FileInputStream(file)) {
            zip.putNextEntry(new ZipEntry(name));
            copy(in, zip, MAX_BYTES);
            zip.closeEntry();
        }
    }

    /** @throws IOException wenn es keine Sicherung von OpenDroidDash ist */
    static Info readInfo(File file) throws IOException {
        try (ZipFile zip = new ZipFile(file)) {
            ZipEntry entry = zip.getEntry(INFO);
            if (entry == null) {
                throw new IOException("Keine Sicherung");
            }
            return Info.read(new BufferedReader(new InputStreamReader(zip.getInputStream(entry), "UTF-8")));
        }
    }

    /** Packt alles aus; die Prüfsummen zeigen dabei beschädigte Dateien an. Mit {@code folder == null} nur zur Probe. */
    static void unpack(File file, File folder) throws IOException {
        readInfo(file);
        long left = MAX_BYTES;
        try (ZipFile zip = new ZipFile(file)) {
            Enumeration<? extends ZipEntry> entries = zip.entries();
            while (entries.hasMoreElements()) {
                ZipEntry entry = entries.nextElement();
                String name = target(entry.getName());
                if (name == null) {
                    continue; // Unbekanntes bleibt draußen, auch Pfade, die anderswohin zeigen.
                }
                try (InputStream in = new BufferedInputStream(zip.getInputStream(entry))) {
                    if (folder == null) {
                        left -= copy(in, null, left);
                        continue;
                    }
                    File target = new File(folder, name);
                    makeFolder(target.getParentFile());
                    try (FileOutputStream out = new FileOutputStream(target)) {
                        left -= copy(in, out, left);
                        out.getFD().sync();
                    }
                }
            }
        }
    }

    /** Erlaubter Name in der Sicherung oder null. */
    private static String target(String name) {
        if (name.startsWith(SETTINGS_PREFIX) && name.endsWith(".xml")) {
            String setting = name.substring(SETTINGS_PREFIX.length(), name.length() - 4);
            return SETTINGS.contains(setting) ? name : null;
        }
        if (!name.startsWith(DATA_PREFIX)) {
            return null;
        }
        String path = name.substring(DATA_PREFIX.length());
        int slash = path.indexOf('/');
        if (slash < 0) {
            return FILES.contains(path) ? name : null;
        }
        String folder = path.substring(0, slash);
        String file = path.substring(slash + 1);
        boolean allowed = folder.equals(TRIPS) ? path.equals(TRIP_LOG) || file.matches("\\d{1,18}\\" + TRIP_SUFFIX)
                : folder.equals(LOGOS) && !file.isEmpty() && !file.startsWith(".") && file.indexOf('/') < 0
                        && file.indexOf('\\') < 0;
        return allowed ? name : null;
    }

    /**
     * Setzt eine ausgepackte Sicherung ein. Fahrten und Tankfüllungen, die seither dazukamen, bleiben erhalten. Darf
     * unterbrochen und wiederholt werden: Was schon eingesetzt ist, fehlt dann im Ordner.
     *
     * @return Beginn der neuesten Fahrt der Sicherung oder 0
     */
    static long apply(File folder, File data, File settings) throws IOException {
        File from = new File(folder, DATA_PREFIX);
        long newest = newestTrip(new File(from, TRIPS));
        merge(new File(from, TRIP_LOG), new File(data, TRIP_LOG));
        merge(new File(from, FUEL), new File(data, FUEL));
        // Android nähme sonst den Stand von vor dem Zurückholen.
        new File(data, FUEL + ".bak").delete();
        for (String name : FILES) {
            move(new File(from, name), new File(data, name));
        }
        for (String name : FOLDERS) {
            String[] files = new File(from, name).list();
            for (String file : files == null ? new String[0] : files) {
                move(new File(from, name + "/" + file), new File(data, name + "/" + file));
            }
        }
        for (String name : SETTINGS) {
            File setting = new File(folder, SETTINGS_PREFIX + name + ".xml");
            if (setting.isFile()) {
                new File(settings, name + ".xml.bak").delete();
                move(setting, new File(settings, name + ".xml"));
            }
        }
        return newest;
    }

    private static void move(File from, File to) throws IOException {
        if (!from.isFile()) {
            return;
        }
        makeFolder(to.getParentFile());
        if (!from.renameTo(to)) {
            throw new IOException("Nicht verschoben: " + to);
        }
    }

    private static void makeFolder(File folder) throws IOException {
        if (!folder.isDirectory() && !folder.mkdirs()) {
            throw new IOException("Kein Ordner " + folder);
        }
    }

    static long newestTrip(File folder) {
        long newest = 0;
        String[] names = folder.list();
        for (String name : names == null ? new String[0] : names) {
            if (name.matches("\\d{1,18}\\" + TRIP_SUFFIX)) {
                newest = Math.max(newest, Long.parseLong(name.substring(0, name.length() - TRIP_SUFFIX.length())));
            }
        }
        return newest;
    }

    /** Ergänzt die ausgepackte Datei um Zeilen, die es nur im jetzigen Stand gibt. */
    private static void merge(File backup, File current) throws IOException {
        if (!backup.isFile() || !current.isFile()) {
            return;
        }
        Map<Long, String> lines = byKey(current);
        lines.putAll(byKey(backup));
        StringBuilder text = new StringBuilder();
        for (String line : lines.values()) {
            text.append(line).append('\n');
        }
        File next = new File(backup.getPath() + ".neu");
        try (FileOutputStream out = new FileOutputStream(next)) {
            copy(new ByteArrayInputStream(text.toString().getBytes("UTF-8")), out, MAX_BYTES);
            out.getFD().sync();
        }
        if (!next.renameTo(backup)) {
            throw new IOException("Nicht umbenannt");
        }
    }

    /** Beide Listen beginnen jede Zeile mit dem Zeitpunkt. */
    private static Map<Long, String> byKey(File file) {
        Map<Long, String> lines = new TreeMap<>();
        try (BufferedReader in = new BufferedReader(new InputStreamReader(new FileInputStream(file), "UTF-8"))) {
            for (String line = in.readLine(); line != null; line = in.readLine()) {
                String key = line.split("[ ;]", 2)[0];
                if (key.matches("\\d{1,18}")) {
                    lines.put(Long.parseLong(key), line);
                }
            }
        } catch (IOException e) {
            // Noch nichts da.
        }
        return lines;
    }

    private static long copy(InputStream in, OutputStream out, long limit) throws IOException {
        byte[] buffer = new byte[16384];
        long sum = 0;
        for (int count = in.read(buffer); count >= 0; count = in.read(buffer)) {
            sum += count;
            if (sum > limit) {
                throw new IOException("Zu groß");
            }
            if (out != null) {
                out.write(buffer, 0, count);
            }
        }
        return sum;
    }
}
