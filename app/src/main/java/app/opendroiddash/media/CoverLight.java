package app.opendroiddash.media;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;

/** Licht in den Farben eines Covers: stark verkleinert und weichgezeichnet, das kostet kaum Rechenzeit. */
final class CoverLight {
    private static final int SIZE = 64;
    /** So hell darf die Fläche hinter weißer Schrift im Mittel höchstens sein (0 bis 255). */
    private static final float MAX_BRIGHTNESS = 58;
    private static final float MAX_GLOW = 95;
    /** Rand des Scheins im Verhältnis zur Kante des Covers. */
    static final float GLOW_MARGIN = 0.25f;

    private CoverLight() {
    }

    /** Hintergrund für den ganzen Bildschirm, dunkel genug für weiße Schrift. */
    static Bitmap backdrop(Bitmap cover) {
        int width = cover.getWidth();
        // Nur die Mitte, die abgerundeten Ecken sind durchsichtig.
        Rect middle = new Rect(width / 16, width / 5, width - width / 16, width - width / 5);
        Bitmap small = shrink(cover, middle, SIZE, SIZE * 9 / 16, 0);
        int[] pixels = blurred(small, 7);
        float dim = Math.min(0.8f, MAX_BRIGHTNESS / Math.max(1, brightness(pixels)));
        for (int i = 0; i < pixels.length; i++) {
            pixels[i] = tone(pixels[i], dim);
        }
        return write(small, pixels);
    }

    /** Schein rund um das Cover; das Bild ist um {@link #GLOW_MARGIN} je Seite größer. */
    static Bitmap glow(Bitmap cover) {
        Bitmap small = shrink(cover, null, SIZE, SIZE, Math.round(SIZE * GLOW_MARGIN / (1 + 2 * GLOW_MARGIN)));
        int[] pixels = blurred(small, 4);
        // Um ein helles Cover blendet der Schein sonst nachts.
        float strength = Math.min(1, MAX_GLOW / Math.max(1, brightness(pixels)));
        for (int i = 0; i < pixels.length; i++) {
            pixels[i] = Math.round((pixels[i] >>> 24) * strength) << 24 | pixels[i] & 0xFFFFFF;
        }
        return write(small, pixels);
    }

    /** Mittlere Helligkeit der sichtbaren Punkte, 0 bis 255. */
    private static float brightness(int[] pixels) {
        double sum = 0;
        double weight = 1;
        for (int pixel : pixels) {
            int alpha = pixel >>> 24;
            sum += alpha * (0.299 * (pixel >> 16 & 255) + 0.587 * (pixel >> 8 & 255) + 0.114 * (pixel & 255));
            weight += alpha;
        }
        return (float) (sum / weight);
    }

    /** Etwas kräftigere Farbe, danach abgedunkelt. */
    private static int tone(int pixel, float dim) {
        int red = pixel >> 16 & 255;
        int green = pixel >> 8 & 255;
        int blue = pixel & 255;
        float gray = 0.299f * red + 0.587f * green + 0.114f * blue;
        return 0xFF000000 | channel(gray + (red - gray) * 1.35f, dim) << 16
                | channel(gray + (green - gray) * 1.35f, dim) << 8 | channel(gray + (blue - gray) * 1.35f, dim);
    }

    private static int channel(float value, float dim) {
        return Math.max(0, Math.min(255, Math.round(value * dim)));
    }

    private static Bitmap shrink(Bitmap source, Rect part, int width, int height, int margin) {
        Bitmap current = source;
        Rect from = part;
        // In Schritten halbieren, sonst fallen beim Verkleinern ganze Bildteile weg.
        while (current.getWidth() >= width * 4) {
            current = Bitmap.createScaledBitmap(current, current.getWidth() / 2, current.getHeight() / 2, true);
            if (from != null) {
                from = new Rect(from.left / 2, from.top / 2, from.right / 2, from.bottom / 2);
            }
        }
        Bitmap small = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        new Canvas(small).drawBitmap(current, from, new Rect(margin, margin, width - margin, height - margin),
                new Paint(Paint.FILTER_BITMAP_FLAG));
        return small;
    }

    private static Bitmap write(Bitmap target, int[] pixels) {
        target.setPixels(pixels, 0, target.getWidth(), 0, 0, target.getWidth(), target.getHeight());
        return target;
    }

    /** Dreimal gemittelt kommt einem echten Weichzeichner sehr nahe. */
    private static int[] blurred(Bitmap bitmap, int radius) {
        int width = bitmap.getWidth();
        int height = bitmap.getHeight();
        int[] pixels = new int[width * height];
        bitmap.getPixels(pixels, 0, width, 0, 0, width, height);
        for (int pass = 0; pass < 3; pass++) {
            pixels = average(pixels, width, height, 1, width, radius);
            pixels = average(pixels, height, width, width, 1, radius);
        }
        return pixels;
    }

    /** Mittelt entlang einer Richtung. Durchsichtige Punkte zählen nur mit ihrem Anteil zur Farbe. */
    private static int[] average(int[] in, int length, int lines, int step, int lineStep, int radius) {
        int[] out = new int[in.length];
        for (int line = 0; line < lines; line++) {
            for (int i = 0; i < length; i++) {
                int alpha = 0;
                int red = 0;
                int green = 0;
                int blue = 0;
                for (int j = i - radius; j <= i + radius; j++) {
                    int pixel = in[line * lineStep + Math.max(0, Math.min(length - 1, j)) * step];
                    int a = pixel >>> 24;
                    alpha += a;
                    red += (pixel >> 16 & 255) * a;
                    green += (pixel >> 8 & 255) * a;
                    blue += (pixel & 255) * a;
                }
                if (alpha > 0) {
                    out[line * lineStep + i * step] = alpha / (2 * radius + 1) << 24 | red / alpha << 16
                            | green / alpha << 8 | blue / alpha;
                }
            }
        }
        return out;
    }
}
