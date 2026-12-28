package app.opendroiddash.radio;

import android.animation.ArgbEvaluator;
import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.view.View;

/** Licht in der Farbe des Senders hinter der ganzen Seite. Neue Farben blenden weich über. */
final class StationLight extends View {
    private static final long FADE_MS = 600;

    private final Paint paint = new Paint(Paint.DITHER_FLAG);
    private RadioStyle style = RadioStyle.LIST;
    private int color = Color.TRANSPARENT;
    private int target = Color.TRANSPARENT;
    private ValueAnimator fade;

    StationLight(Context context) {
        super(context);
    }

    /** @param color durchsichtig für kein Licht */
    void show(RadioStyle style, int color) {
        this.style = style;
        if (target == color) {
            invalidate();
            return;
        }
        target = color;
        if (fade != null) {
            fade.cancel();
        }
        // Von oder nach "aus" ändert sich nur die Stärke, nicht der Farbton.
        int from = Color.alpha(this.color) == 0 ? color & 0xFFFFFF : this.color;
        int to = Color.alpha(color) == 0 ? this.color & 0xFFFFFF : color;
        fade = ValueAnimator.ofObject(new ArgbEvaluator(), from, to).setDuration(FADE_MS);
        fade.addUpdateListener(animation -> {
            this.color = (int) animation.getAnimatedValue();
            invalidate();
        });
        fade.start();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        if (Color.alpha(color) == 0) {
            return;
        }
        float dp = getResources().getDisplayMetrics().density;
        canvas.scale(dp, dp);
        paint.setShader(StationCard.glow(color, Math.round(Color.alpha(color) * style.lightStrength),
                style.lightX, style.lightY, style.lightWidth, style.lightHeight));
        canvas.drawRect(0, 0, getWidth() / dp, getHeight() / dp, paint);
    }
}
