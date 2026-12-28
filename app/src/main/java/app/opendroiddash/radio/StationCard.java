package app.opendroiddash.radio;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;

/** Karte aus dunklem Glas, von unten in der Farbe des Senders beleuchtet. */
final class StationCard {
    private static final float RADIUS_DP = 18;
    private static final float LOGO_WIDTH = 0.7f;
    private static final float LOGO_HEIGHT = 0.58f;

    private StationCard() {
    }

    /** @param station null für eine leere Karte */
    static void draw(Context context, Canvas canvas, Station station, RectF box, int fallback) {
        float dp = context.getResources().getDisplayMetrics().density;
        float radius = RADIUS_DP * dp;
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
        paint.setShader(new LinearGradient(0, box.top, 0, box.bottom, 0xFF262A32, 0xFF0D0F12, Shader.TileMode.CLAMP));
        canvas.drawRoundRect(box, radius, radius, paint);
        if (station != null) {
            int color = LogoImages.color(context, station, fallback);
            paint.setShader(glow(color, 0x9E, box.centerX(), box.bottom + box.height() * 0.08f,
                    box.width() * 0.86f, box.height() * 0.95f));
            canvas.drawRoundRect(box, radius, radius, paint);
            RectF logo = new RectF(box);
            logo.inset(box.width() * (1 - LOGO_WIDTH) / 2, box.height() * (1 - LOGO_HEIGHT) / 2);
            LogoImages.draw(context, canvas, station, logo, 0.5f, 255);
        }
        Paint border = new Paint(Paint.ANTI_ALIAS_FLAG);
        border.setStyle(Paint.Style.STROKE);
        border.setStrokeWidth(dp);
        border.setColor(0x2BFFFFFF);
        RectF line = new RectF(box);
        line.inset(dp / 2, dp / 2);
        canvas.drawRoundRect(line, radius, radius, border);
    }

    /** Elliptischer Lichtschein, der weich ausläuft. */
    static Shader glow(int color, int alpha, float x, float y, float radiusX, float radiusY) {
        int rgb = color & 0xFFFFFF;
        Shader shader = new RadialGradient(0, 0, 1,
                new int[]{alpha << 24 | rgb, alpha * 3 / 10 << 24 | rgb, rgb}, new float[]{0, 0.55f, 1},
                Shader.TileMode.CLAMP);
        Matrix matrix = new Matrix();
        matrix.setScale(radiusX, radiusY);
        matrix.postTranslate(x, y);
        shader.setLocalMatrix(matrix);
        return shader;
    }
}
