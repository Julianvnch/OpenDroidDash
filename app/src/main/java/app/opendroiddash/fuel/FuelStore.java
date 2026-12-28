package app.opendroiddash.fuel;

import android.content.Context;
import android.util.AtomicFile;
import android.util.Log;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;

/**
 * Datei mit einer Zeile je Tankvorgang. Geschrieben wird immer die ganze Datei auf einmal: Geht dabei der Strom
 * weg, bleibt der vorige Stand erhalten.
 */
final class FuelStore {
    private static final String CHARSET = "UTF-8";

    private FuelStore() {
    }

    static FuelBook load(Context context) {
        AtomicFile file = file(context);
        try {
            return FuelBook.parse(new String(file.readFully(), CHARSET));
        } catch (IOException e) {
            return new FuelBook(); // Noch nichts eingetragen.
        }
    }

    static boolean save(Context context, FuelBook book) {
        AtomicFile file = file(context);
        FileOutputStream out = null;
        try {
            out = file.startWrite();
            out.write(book.format().getBytes(CHARSET));
            file.finishWrite(out);
            return true;
        } catch (IOException e) {
            Log.w("OpenDroidDash", "Tankbuch nicht gespeichert", e);
            file.failWrite(out);
            return false;
        }
    }

    private static AtomicFile file(Context context) {
        return new AtomicFile(new File(context.getFilesDir(), "tankbuch.csv"));
    }
}
