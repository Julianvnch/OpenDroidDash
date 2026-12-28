package app.opendroiddash.diagnostics;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.zip.Deflater;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/**
 * Alle Dateien einer installierten App. Bei System-Apps liegt der Programmcode oft nicht in der
 * APK, sondern daneben im Ordner "oat", deshalb reicht die APK allein nicht immer.
 */
final class AppFiles {
    private static final int MAX_DEPTH = 5;

    final File apk;
    final Set<File> files = new TreeSet<>();

    private AppFiles(File apk) {
        this.apk = apk;
    }

    /** @param extras weitere Dateien oder Ordner, etwa Teil-APKs und Bibliotheken */
    static AppFiles collect(File apk, List<String> extras) {
        AppFiles result = new AppFiles(apk);
        result.files.add(apk);
        for (String extra : extras) {
            result.add(new File(extra), "", MAX_DEPTH);
        }
        File folder = apk.getParentFile();
        if (folder != null && !result.isShared(folder)) {
            result.add(folder, "", MAX_DEPTH);
        } else if (folder != null) {
            String name = apk.getName();
            int dot = name.lastIndexOf('.');
            result.add(new File(folder, "oat"), (dot < 0 ? name : name.substring(0, dot)) + ".",
                    MAX_DEPTH);
        }
        return result;
    }

    /** true, wenn im selben Ordner auch andere Apps liegen, etwa direkt in /system/app. */
    private boolean isShared(File folder) {
        File[] entries = folder.listFiles();
        if (entries != null) {
            for (File entry : entries) {
                if (entry.getName().endsWith(".apk") && !files.contains(entry)) {
                    return true;
                }
            }
        }
        return false;
    }

    private void add(File file, String prefix, int depth) {
        File[] entries = file.listFiles();
        if (entries == null) {
            if (file.isFile() && file.getName().startsWith(prefix)) {
                files.add(file);
            }
        } else if (depth > 0) {
            for (File entry : entries) {
                add(entry, prefix, depth - 1);
            }
        }
    }

    long size() {
        long size = 0;
        for (File file : files) {
            size += file.length();
        }
        return size;
    }

    /**
     * Gesperrte Nebendateien werden übersprungen und in contents.txt genannt.
     *
     * @throws IOException wenn die APK selbst nicht lesbar ist oder das Schreiben scheitert
     */
    void writeZip(OutputStream out, String info, String report) throws IOException {
        StringBuilder content = new StringBuilder(info).append("\nFiles:\n");
        ZipOutputStream zip = new ZipOutputStream(out);
        zip.setLevel(Deflater.BEST_SPEED); // APKs sind schon gepackt, der Prozessor des Radios ist langsam.
        for (File file : files) {
            try (InputStream in = open(file)) {
                if (in == null) {
                    content.append("UNREADABLE: ").append(file.getPath()).append('\n');
                    continue;
                }
                zip.putNextEntry(new ZipEntry(file.getPath().replaceFirst("^/+", "")));
                byte[] buffer = new byte[64 * 1024];
                int count;
                while ((count = in.read(buffer)) > 0) {
                    zip.write(buffer, 0, count);
                }
                zip.closeEntry();
                content.append(file.getPath()).append(", ").append(file.length()).append(" bytes\n");
            }
        }
        text(zip, "contents.txt", content.toString());
        text(zip, "opendroiddash-report.txt", report);
        zip.finish();
    }

    private InputStream open(File file) throws IOException {
        try {
            return new FileInputStream(file);
        } catch (IOException e) {
            if (file.equals(apk)) {
                throw e;
            }
            return null;
        }
    }

    private static void text(ZipOutputStream zip, String name, String text) throws IOException {
        zip.putNextEntry(new ZipEntry(name));
        zip.write(text.getBytes(StandardCharsets.UTF_8));
        zip.closeEntry();
    }
}
