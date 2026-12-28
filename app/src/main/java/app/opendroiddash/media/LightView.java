package app.opendroiddash.media;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.view.View;

import app.opendroiddash.ui.Palette;

/** Umgebungslicht aus dem Cover über den ganzen Bildschirm. Neue Farben blenden weich über. */
final class LightView extends View {
    private static final long FADE_MS = 600;

    private final Paint picture = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.DITHER_FLAG);
    private final Paint shade = new Paint(Paint.DITHER_FLAG);
    private final RectF box = new RectF();
    private Bitmap current;
    private Bitmap previous;
    private float mix = 1;
    private ValueAnimator fade;

    LightView(Context context) {
        super(context);
    }

    /** @param light Bild aus {@link CoverLight#backdrop} oder null für den normalen Hintergrund */
    void show(Bitmap light) {
        if (fade != null) {
            fade.cancel();
        }
        previous = current;
        current = light;
        fade = ValueAnimator.ofFloat(0, 1).setDuration(FADE_MS);
        fade.addUpdateListener(animation -> {
            mix = (float) animation.getAnimatedValue();
            if (mix == 1) {
                previous = null;
            }
            invalidate();
        });
        fade.start();
    }

    @Override
    protected void onSizeChanged(int width, int height, int oldWidth, int oldHeight) {
        box.set(0, 0, width, height);
        // Nach unten dunkler, damit das Licht von oben kommt wie im Rest der Oberfläche.
        shade.setShader(new LinearGradient(0, 0, 0, height, new int[]{Palette.ground(0x14), Palette.ground(0x5C), Palette.ground(0xD9)},
                new float[]{0, 0.55f, 1}, Shader.TileMode.CLAMP));
    }

    @Override
    protected void onDraw(Canvas canvas) {
        // Das alte Bild bleibt darunter voll stehen, sonst wird es beim Überblenden kurz dunkel.
        draw(canvas, previous, current == null ? 1 - mix : 1);
        draw(canvas, current, mix);
    }

    private void draw(Canvas canvas, Bitmap light, float alpha) {
        if (light != null) {
            picture.setAlpha(Math.round(alpha * 255));
            shade.setAlpha(Math.round(alpha * 255));
            canvas.drawBitmap(light, null, box, picture);
            canvas.drawRect(box, shade);
        }
    }
}
