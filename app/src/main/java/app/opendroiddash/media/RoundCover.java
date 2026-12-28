package app.opendroiddash.media;

import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Shader;

/** Schneidet Bilder für Cover zu. */
public final class RoundCover {
    private RoundCover() {
    }

    /**
     * Mittig quadratisch zugeschnitten und abgerundet.
     *
     * @return null ohne brauchbares Bild
     */
    public static Bitmap of(Bitmap source, int size, float radius) {
        if (source == null || source.getWidth() == 0 || source.getHeight() == 0) {
            return null;
        }
        Bitmap small = source;
        while (Math.min(small.getWidth(), small.getHeight()) >= size * 2) {
            small = Bitmap.createScaledBitmap(small, small.getWidth() / 2, small.getHeight() / 2, true);
        }
        float scale = size / (float) Math.min(small.getWidth(), small.getHeight());
        Matrix matrix = new Matrix();
        matrix.setScale(scale, scale);
        matrix.postTranslate((size - small.getWidth() * scale) / 2, (size - small.getHeight() * scale) / 2);
        BitmapShader shader = new BitmapShader(small, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
        shader.setLocalMatrix(matrix);
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        paint.setShader(shader);
        Bitmap result = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        new Canvas(result).drawRoundRect(0, 0, size, size, radius, radius, paint);
        return result;
    }
}
