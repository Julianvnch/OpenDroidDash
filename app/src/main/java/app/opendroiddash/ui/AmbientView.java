package app.opendroiddash.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.util.AttributeSet;
import android.view.View;

/**
 * Umgebungslicht in der Akzentfarbe wie die Ambientebeleuchtung im Auto: ein Schein am oberen Rand
 * und, auf der Startseite, Licht hinter und unter dem Wagen. Gerechnet wird nur bei neuer Größe.
 */
public final class AmbientView extends View {
    private final Paint paint = new Paint(Paint.DITHER_FLAG);
    private int color;
    private boolean aroundCar;

    public AmbientView(Context context, AttributeSet attrs) {
        super(context, attrs);
    }

    void setColor(int accent) {
        color = accent & 0xFFFFFF;
        invalidate();
    }

    /** Licht um den Wagen, dessen Bild rechts auf der Startseite sitzt. */
    public void showAroundCar() {
        aroundCar = true;
        invalidate();
    }

    /** Koordinaten in dp des Entwurfs. */
    @Override
    protected void onDraw(Canvas canvas) {
        float density = getResources().getDisplayMetrics().density;
        canvas.scale(density, density);
        float width = getWidth() / density;
        if (aroundCar) {
            glow(canvas, width - 330, 235, 470, 250, 0x4D);
            glow(canvas, width - 330, 425, 500, 95, 0x61);
        } else {
            glow(canvas, width / 2, 0, width * 0.62f, 110, 0x47);
        }
    }

    private void glow(Canvas canvas, float x, float y, float radiusX, float radiusY, int alpha) {
        Shader shader = new RadialGradient(0, 0, 1,
                new int[]{alpha << 24 | color, alpha * 2 / 5 << 24 | color, color},
                new float[]{0, 0.45f, 1}, Shader.TileMode.CLAMP);
        Matrix matrix = new Matrix();
        matrix.setScale(radiusX, radiusY);
        matrix.postTranslate(x, y);
        shader.setLocalMatrix(matrix);
        paint.setShader(shader);
        canvas.drawRect(x - radiusX, y - radiusY, x + radiusX, y + radiusY, paint);
    }
}
