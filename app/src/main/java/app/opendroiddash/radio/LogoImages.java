package app.opendroiddash.radio;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.LruCache;

import java.io.File;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import app.opendroiddash.ui.Fonts;

/** Lädt und zeichnet Senderlogos. Ohne Bild steht dort der Name, ohne Namen die Frequenz. */
final class LogoImages {
    private static final int CACHE_KB = 10 * 1024;
    private static final int SAMPLES = 24;

    private static final LruCache<String, Bitmap> CACHE = new LruCache<String, Bitmap>(CACHE_KB) {
        @Override
        protected int sizeOf(String key, Bitmap value) {
            return value.getByteCount() / 1024;
        }
    };
    private static final Map<String, Integer> COLORS = new HashMap<>();
    private static final Paint PICTURE = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.ANTI_ALIAS_FLAG);
    private static final Paint TEXT = new Paint(Paint.ANTI_ALIAS_FLAG);
    private static final RectF TARGET = new RectF();

    private LogoImages() {
    }

    /** Im Hintergrund aufrufen, dann öffnet sich die Seite ohne Ruckeln. */
    static void preload(Context context, List<Station> stations) {
        for (Station station : stations) {
            get(context, station);
        }
    }

    /** @return null ohne Logo oder wenn das eigene Bild fehlt */
    static Bitmap get(Context context, Station station) {
        Logo logo = station.logo();
        String file = station.file();
        if (file == null && (logo == null || logo.image == 0)) {
            return null;
        }
        Bitmap bitmap = CACHE.get(station.image);
        if (bitmap != null) {
            return bitmap;
        }
        if (logo != null) {
            BitmapFactory.Options options = new BitmapFactory.Options();
            options.inScaled = false;
            bitmap = BitmapFactory.decodeResource(context.getResources(), logo.image, options);
        } else {
            bitmap = BitmapFactory.decodeFile(new File(OwnLogos.folder(context), file).getPath());
        }
        if (bitmap != null) {
            bitmap.setHasMipMap(true); // Sonst werden die Ränder beim Verkleinern stufig.
            CACHE.put(station.image, bitmap);
        }
        return bitmap;
    }

    /** Nach dem Ersetzen eines eigenen Bilds. */
    static void forget(String image) {
        CACHE.remove(image);
        COLORS.remove(image);
    }

    /** Lichtfarbe des Senders. UI-Thread. */
    static int color(Context context, Station station, int fallback) {
        Logo logo = station.logo();
        if (logo != null && logo.color != 0) {
            return logo.color;
        }
        Bitmap bitmap = get(context, station);
        if (bitmap == null) {
            return fallback;
        }
        Integer known = COLORS.get(station.image);
        if (known == null) {
            known = averageColor(bitmap, fallback);
            COLORS.put(station.image, known);
        }
        return known;
    }

    /** Mittel der kräftigen Farben; Schwarz, Weiß und Grau zählen nicht. */
    private static int averageColor(Bitmap bitmap, int fallback) {
        Bitmap small = Bitmap.createScaledBitmap(bitmap, SAMPLES, SAMPLES, true);
        int[] pixels = new int[SAMPLES * SAMPLES];
        small.getPixels(pixels, 0, SAMPLES, 0, 0, SAMPLES, SAMPLES);
        float[] hsv = new float[3];
        float red = 0;
        float green = 0;
        float blue = 0;
        float sum = 0;
        for (int pixel : pixels) {
            Color.colorToHSV(pixel, hsv);
            float weight = hsv[1] * hsv[1] * hsv[2] * Color.alpha(pixel) / 255;
            red += Color.red(pixel) * weight;
            green += Color.green(pixel) * weight;
            blue += Color.blue(pixel) * weight;
            sum += weight;
        }
        return sum < pixels.length * 0.02f ? fallback
                : Color.rgb(Math.round(red / sum), Math.round(green / sum), Math.round(blue / sum));
    }

    /**
     * Zeichnet das Logo so groß wie möglich in den Kasten. UI-Thread.
     *
     * @param align 0 links, 0.5 Mitte, 1 rechts
     */
    static void draw(Context context, Canvas canvas, Station station, RectF box, float align, int alpha) {
        Bitmap bitmap = get(context, station);
        if (bitmap == null) {
            drawText(context, canvas, station, box, align, alpha);
            return;
        }
        float scale = Math.min(box.width() / bitmap.getWidth(), box.height() / bitmap.getHeight());
        float width = bitmap.getWidth() * scale;
        float height = bitmap.getHeight() * scale;
        float left = box.left + (box.width() - width) * align;
        TARGET.set(left, box.centerY() - height / 2, left + width, box.centerY() + height / 2);
        PICTURE.setAlpha(alpha);
        canvas.drawBitmap(bitmap, null, TARGET, PICTURE);
    }

    /** Schriftzug aus dem Namen; lange Namen stehen in zwei Zeilen. */
    private static void drawText(Context context, Canvas canvas, Station station, RectF box, float align, int alpha) {
        boolean named = !station.name().isEmpty();
        String[] lines = named ? lines(station.name()) : new String[]{Frequency.text(station.khz)};
        TEXT.setTypeface(named ? Fonts.medium(context) : Fonts.light(context));
        TEXT.setColor(Color.WHITE);
        TEXT.setAlpha(alpha);
        TEXT.setTextSize(100);
        float widest = 0;
        for (String line : lines) {
            widest = Math.max(widest, TEXT.measureText(line));
        }
        float size = Math.min(box.height() * (lines.length > 1 ? 0.46f : named ? 0.58f : 0.8f),
                100 * box.width() / Math.max(widest, 1));
        TEXT.setTextSize(size);
        float y = box.centerY() + size * 0.36f - (lines.length - 1) * size * 0.5f;
        for (String line : lines) {
            canvas.drawText(line, box.left + (box.width() - TEXT.measureText(line)) * align, y, TEXT);
            y += size;
        }
    }

    /** Teilt lange Namen am Leerzeichen, das der Mitte am nächsten liegt. */
    static String[] lines(String name) {
        int best = -1;
        for (int i = name.indexOf(' '); i >= 0; i = name.indexOf(' ', i + 1)) {
            if (best < 0 || Math.abs(i - name.length() / 2) < Math.abs(best - name.length() / 2)) {
                best = i;
            }
        }
        return name.length() < 10 || best < 0 ? new String[]{name}
                : new String[]{name.substring(0, best), name.substring(best + 1)};
    }
}
