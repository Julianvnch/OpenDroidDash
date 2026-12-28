package app.opendroiddash.diagnostics;

import android.annotation.TargetApi;
import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.provider.MediaStore;

import java.io.File;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Kopiert eine installierte App samt Diagnosebericht in eine ZIP-Datei. Liest nur, was Android
 * jeder App zeigt; am Radio ändert sich nichts. Nicht im UI-Thread aufrufen.
 */
final class AppExport {
    private final Context context;
    /** Mit Paketnamen, damit ein Export keinen anderen überschreibt. */
    private final String fileName;
    private final AppFiles files;
    private final String info;
    private final String report;

    AppExport(Context context, String packageName, String report)
            throws PackageManager.NameNotFoundException {
        this.context = context;
        this.report = report;
        fileName = "opendroiddash-" + packageName + ".zip";
        PackageManager pm = context.getPackageManager();
        ApplicationInfo app =
                pm.getApplicationInfo(packageName, PackageManager.GET_SHARED_LIBRARY_FILES);
        PackageInfo details = pm.getPackageInfo(packageName, 0);
        List<String> extras = new ArrayList<>();
        if (app.splitSourceDirs != null) {
            Collections.addAll(extras, app.splitSourceDirs);
        }
        if (app.nativeLibraryDir != null) {
            extras.add(app.nativeLibraryDir);
        }
        if (app.sharedLibraryFiles != null) {
            Collections.addAll(extras, app.sharedLibraryFiles);
        }
        files = AppFiles.collect(new File(app.sourceDir), extras);
        info = "App: " + app.loadLabel(pm) + "\nPackage: " + packageName
                + "\nVersion: " + details.versionName
                + "\nSystem app: " + ((app.flags & ApplicationInfo.FLAG_SYSTEM) != 0 ? "yes" : "no")
                + "\nShared user ID: " + details.sharedUserId + "\n";
    }

    /** Schreibt auf alle erreichbaren Speicher und liefert die Orte; leer, wenn nichts ging. */
    List<String> save() {
        List<String> saved = new ArrayList<>();
        // Dateimanager kommen ab Android 11 nicht mehr an die App-Ordner, wohl aber an Downloads.
        String download = Build.VERSION.SDK_INT >= 29 ? saveToDownloads() : null;
        if (download != null) {
            saved.add(download);
        }
        File[] dirs = context.getExternalFilesDirs(null);
        for (int i = 0; i < dirs.length; i++) {
            // Index 0 ist der interne Speicher, dort reicht eine Kopie.
            if (dirs[i] == null || (i == 0 && download != null)) {
                continue;
            }
            if (!hasSpace(dirs[i])) {
                continue;
            }
            File file = new File(dirs[i], fileName);
            try (FileOutputStream out = new FileOutputStream(file)) {
                files.writeZip(out, info, report);
                writeThrough(out);
                saved.add(file.getPath());
            } catch (IOException e) {
                file.delete(); // Voll oder schreibgeschützt: keine halbe Datei zurücklassen.
            }
        }
        return saved;
    }

    /** Etwas Reserve, damit dem Radio nicht der Speicher ausgeht. */
    private boolean hasSpace(File folder) {
        return folder.getUsableSpace() > files.size() + 50L * 1024 * 1024;
    }

    /** Ohne das bleibt die Datei leer, wenn der USB-Stick kurz nach dem Speichern abgezogen wird. */
    static void writeThrough(FileOutputStream out) {
        try {
            out.getFD().sync();
        } catch (IOException e) {
            // Nicht jeder Speicher kann das; geschrieben wird dann etwas später.
        }
    }

    @TargetApi(29)
    private String saveToDownloads() {
        File internal = context.getExternalFilesDir(null);
        if (internal != null && !hasSpace(internal)) {
            return null;
        }
        ContentResolver resolver = context.getContentResolver();
        Uri uri = null;
        try {
            // Trifft nur den eigenen früheren Export, fremde Dateien sieht OpenDroidDash hier nicht.
            resolver.delete(MediaStore.Downloads.EXTERNAL_CONTENT_URI,
                    MediaStore.Downloads.DISPLAY_NAME + "=?", new String[]{fileName});
            ContentValues values = new ContentValues();
            values.put(MediaStore.Downloads.DISPLAY_NAME, fileName);
            values.put(MediaStore.Downloads.MIME_TYPE, "application/zip");
            values.put(MediaStore.Downloads.IS_PENDING, 1);
            uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values);
            if (uri == null) {
                return null;
            }
            try (OutputStream out = resolver.openOutputStream(uri)) {
                if (out == null) {
                    throw new FileNotFoundException(uri.toString());
                }
                files.writeZip(out, info, report);
            }
            values.clear();
            values.put(MediaStore.Downloads.IS_PENDING, 0);
            resolver.update(uri, values, null, null);
            return Environment.DIRECTORY_DOWNLOADS + "/" + displayName(resolver, uri);
        } catch (IOException | RuntimeException e) {
            // Manche Firmware hat keinen brauchbaren Medienspeicher; dann bleibt der App-Ordner.
            if (uri != null) {
                try {
                    resolver.delete(uri, null, null);
                } catch (RuntimeException ignored) {
                    // Unfertige Einträge räumt Android selbst weg.
                }
            }
            return null;
        }
    }

    /** Android hängt eine Nummer an, wenn der Name schon vergeben ist. */
    @TargetApi(29)
    private String displayName(ContentResolver resolver, Uri uri) {
        try (Cursor cursor = resolver.query(uri,
                new String[]{MediaStore.Downloads.DISPLAY_NAME}, null, null, null)) {
            return cursor != null && cursor.moveToFirst() ? cursor.getString(0) : fileName;
        }
    }
}
