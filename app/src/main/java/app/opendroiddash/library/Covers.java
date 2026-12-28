package app.opendroiddash.library;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.media.MediaMetadataRetriever;
import android.os.Handler;
import android.os.Looper;
import android.util.LruCache;
import android.widget.ImageView;

import java.io.File;
import java.io.IOException;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

import app.opendroiddash.R;
import app.opendroiddash.media.RoundCover;

/** Cover aus den Musikdateien oder ihrem Ordner. Ein eigener Thread, damit lange Listen nichts aufhalten. */
final class Covers {
    interface Callback {
        /** @param cover null, wenn es keins gibt */
        void onCover(Bitmap cover);
    }

    /** Wie die Tasten, damit alles zusammenpasst. */
    private static final float RADIUS_DP = 8;
    private static final String[] FOLDER_IMAGES = {"cover.jpg", "folder.jpg", "front.jpg", "cover.png", "folder.png"};
    private static final Bitmap NONE = Bitmap.createBitmap(1, 1, Bitmap.Config.ALPHA_8);
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static final ThreadPoolExecutor EXECUTOR = new ThreadPoolExecutor(
            1, 1, 10, TimeUnit.SECONDS, new LinkedBlockingQueue<Runnable>());
    private static final LruCache<String, Bitmap> CACHE = new LruCache<String, Bitmap>(8 * 1024) {
        @Override
        protected int sizeOf(String key, Bitmap cover) {
            return 1 + cover.getByteCount() / 1024;
        }
    };

    static {
        EXECUTOR.allowCoreThreadTimeOut(true);
    }

    private Covers() {
    }

    /** Lädt ein kleines Cover in die Ansicht. Wiederverwendete Zeilen zeigen nie das falsche. */
    static void show(ImageView view, String path, int size) {
        String key = size + path;
        view.setTag(R.id.cover, key);
        Bitmap known = CACHE.get(key);
        if (known != null) {
            set(view, known);
            return;
        }
        view.setImageResource(R.drawable.cover_empty);
        float radius = RADIUS_DP * view.getResources().getDisplayMetrics().density;
        EXECUTOR.execute(() -> {
            if (!key.equals(view.getTag(R.id.cover))) {
                return; // Schon weitergeblättert.
            }
            Bitmap cover = RoundCover.of(read(path, size), size, radius);
            Bitmap result = cover == null ? NONE : cover;
            CACHE.put(key, result);
            MAIN.post(() -> {
                if (key.equals(view.getTag(R.id.cover))) {
                    set(view, result);
                }
            });
        });
    }

    private static void set(ImageView view, Bitmap cover) {
        if (cover == NONE) {
            view.setImageResource(R.drawable.cover_empty);
        } else {
            view.setImageBitmap(cover);
        }
    }

    /** Volles Bild für die große Ansicht. */
    static void load(String path, int size, Callback callback) {
        EXECUTOR.execute(() -> {
            Bitmap cover = read(path, size);
            MAIN.post(() -> callback.onCover(cover));
        });
    }

    private static Bitmap read(String path, int size) {
        byte[] embedded = null;
        MediaMetadataRetriever file = new MediaMetadataRetriever();
        try {
            file.setDataSource(path);
            embedded = file.getEmbeddedPicture();
        } catch (RuntimeException e) {
            // Beschädigte Datei oder Stick abgezogen.
        }
        try {
            file.release();
        } catch (IOException | RuntimeException e) {
            // Beim Schließen ist nichts mehr zu retten.
        }
        if (embedded != null) {
            Bitmap cover = decode(embedded, null, size);
            if (cover != null) {
                return cover;
            }
        }
        for (String name : FOLDER_IMAGES) {
            File image = new File(new File(path).getParentFile(), name);
            if (image.isFile()) {
                return decode(null, image.getPath(), size);
            }
        }
        return null;
    }

    /** Verkleinert schon beim Lesen, manche Cover haben mehrere tausend Pixel. */
    private static Bitmap decode(byte[] data, String path, int size) {
        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inJustDecodeBounds = true;
        decode(data, path, options);
        options.inJustDecodeBounds = false;
        options.inSampleSize = 1;
        while (Math.min(options.outWidth, options.outHeight) / (options.inSampleSize * 2) >= size) {
            options.inSampleSize *= 2;
        }
        return decode(data, path, options);
    }

    private static Bitmap decode(byte[] data, String path, BitmapFactory.Options options) {
        return data != null ? BitmapFactory.decodeByteArray(data, 0, data.length, options)
                : BitmapFactory.decodeFile(path, options);
    }
}
