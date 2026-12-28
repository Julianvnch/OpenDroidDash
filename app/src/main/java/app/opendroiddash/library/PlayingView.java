package app.opendroiddash.library;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.os.SystemClock;
import android.util.AttributeSet;
import android.view.View;

/** Vier Balken neben dem laufenden Titel, die sich bewegen, solange er spielt. */
final class PlayingView extends View {
    private static final int BARS = 4;
    /** Selten genug, damit das Radio dabei nichts zu tun hat. */
    private static final long FRAME_MS = 90;

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private boolean moving;

    public PlayingView(Context context, AttributeSet attrs) {
        super(context, attrs);
    }

    void show(int color, boolean moving) {
        paint.setColor(color);
        this.moving = moving;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float step = getWidth() / (BARS * 1.6f - 0.6f);
        double time = SystemClock.uptimeMillis() / 1000d;
        for (int i = 0; i < BARS; i++) {
            double wave = Math.sin(time * (5.1 + i * 1.3) + i * 2.1) * Math.sin(time * 2.3 + i);
            float height = getHeight() * (moving ? 0.62f + 0.36f * (float) wave : 0.24f);
            float left = i * 1.6f * step;
            canvas.drawRoundRect(left, getHeight() - height, left + step, getHeight(), step / 3, step / 3, paint);
        }
        if (moving) {
            postInvalidateDelayed(FRAME_MS);
        }
    }
}
