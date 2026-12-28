package app.opendroiddash.radio;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** Eigene Senderbilder: sucht sie im Ordner "Logos" auf USB-Sticks und kopiert sie in die App. Nicht im UI-Thread. */
final class OwnLogos {
    private static final String FOLDER = "Logos";
    private static final int MAX_FOUND = 60;
    private static final int MAX_WIDTH = 680;
    private static final int THUMB_WIDTH = 200;

    /** Gefundenes Bild mit kleiner Vorschau. */
    static final class Found {
        final File file;
        final String name;
        final Bitmap thumb;

        private Found(File file, Bitmap thumb) {
            this.file = file;
            this.thumb = thumb;
            name = file.getName().replaceFirst("\\.[^.]*$", "");
        }
    }

    private OwnLogos() {
    }

    static File folder(Context context) {
        return new File(context.getFilesDir(), "logos");
    }

    /** Dateinamen der schon übernommenen Bilder. */
    static List<String> imported(Context context) {
        String[] names = folder(context).list();
        if (names == null) {
            return new ArrayList<>();
        }
        Arrays.sort(names, String.CASE_INSENSITIVE_ORDER);
        return Arrays.asList(names);
    }

    static List<Found> find(Context context) {
        List<Found> found = new ArrayList<>();
        for (File root : roots(context)) {
            for (File folder : list(root)) {
                if (!folder.getName().equalsIgnoreCase(FOLDER)) {
                    continue;
                }
                for (File file : list(folder)) {
                    Bitmap thumb = found.size() < MAX_FOUND && isImage(file) ? decode(file, THUMB_WIDTH) : null;
                    if (thumb != null) {
                        found.add(new Found(file, thumb));
                    }
                }
            }
        }
        return found;
    }

    /** Interner Speicher und alle Sticks; manche Firmware nennt sie nur an einer der beiden Stellen. */
    private static Set<File> roots(Context context) {
        Set<File> roots = new LinkedHashSet<>();
        for (File folder : context.getExternalFilesDirs(null)) {
            String path = folder == null ? "" : folder.getPath();
            int end = path.indexOf("/Android/data/");
            if (end > 0) {
                roots.add(new File(path.substring(0, end)));
            }
        }
        roots.addAll(Arrays.asList(list(new File("/storage"))));
        return roots;
    }

    private static File[] list(File folder) {
        File[] files = folder.listFiles();
        if (files == null) {
            return new File[0];
        }
        Arrays.sort(files);
        return files;
    }

    private static boolean isImage(File file) {
        String name = file.getName().toLowerCase(Locale.ROOT);
        return !name.startsWith(".") && (name.endsWith(".png") || name.endsWith(".jpg") || name.endsWith(".jpeg")
                || name.endsWith(".webp"));
    }

    private static Bitmap decode(File file, int maxWidth) {
        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(file.getPath(), options);
        int longSide = Math.max(options.outWidth, options.outHeight);
        if (longSide <= 0) {
            return null;
        }
        options.inJustDecodeBounds = false;
        options.inSampleSize = 1;
        while (longSide / (options.inSampleSize * 2) >= maxWidth) {
            options.inSampleSize *= 2;
        }
        return BitmapFactory.decodeFile(file.getPath(), options);
    }

    /** @return Dateiname in {@link #folder} oder null, wenn das Kopieren nicht ging */
    static String copy(Context context, Found found) {
        Bitmap bitmap = decode(found.file, MAX_WIDTH);
        File folder = folder(context);
        if (bitmap == null || !folder.isDirectory() && !folder.mkdirs()) {
            return null;
        }
        String name = found.name.replaceAll("[\\p{Cntrl}|/]", " ").trim() + ".png";
        File target = new File(folder, name);
        try (FileOutputStream out = new FileOutputStream(target)) {
            if (bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)) {
                return name;
            }
        } catch (IOException e) {
            // Speicher voll: die halbe Datei verschwindet unten.
        }
        target.delete();
        return null;
    }
}
