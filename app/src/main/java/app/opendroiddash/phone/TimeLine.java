package app.opendroiddash.phone;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.util.AttributeSet;
import android.view.View;

import app.opendroiddash.media.ProgressView;
import app.opendroiddash.ui.Fonts;
import app.opendroiddash.ui.Palette;

/** Stelle im Titel. Über Bluetooth lässt sich nicht spulen, deshalb ohne Knopf. */
public final class TimeLine extends View {
    private static final long TICK_MS = 500;

    private final Paint bar = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float density = getResources().getDisplayMetrics().density;
    private final Runnable tick = this::tick;
    private CarBluetooth.Music music;
    private int accent;

    public TimeLine(Context context, AttributeSet attributes) {
        super(context, attributes);
        bar.setStrokeCap(Paint.Cap.ROUND);
        bar.setStrokeWidth(6 * density);
        text.setColor(Palette.secondary());
        text.setTextSize(24 * density);
        text.setTypeface(Fonts.regular(context));
    }

    void show(CarBluetooth.Music music, int accent) {
        this.music = music;
        this.accent = accent;
        setVisibility(music.duration > 0 ? VISIBLE : INVISIBLE);
        tick();
    }

    private void tick() {
        removeCallbacks(tick);
        invalidate();
        if (music != null && music.playing && music.duration > 0 && isShown()) {
            postDelayed(tick, TICK_MS);
        }
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        removeCallbacks(tick);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        if (music == null || music.duration <= 0) {
            return;
        }
        long position = music.positionNow();
        float y = 12 * density;
        float left = 4 * density;
        float right = getWidth() - left;
        bar.setColor(Palette.text(0x40));
        canvas.drawLine(left, y, right, y, bar);
        bar.setColor(accent);
        canvas.drawLine(left, y, left + (right - left) * position / music.duration, y, bar);
        float baseline = y + 38 * density;
        text.setTextAlign(Paint.Align.LEFT);
        canvas.drawText(ProgressView.time(position), 0, baseline, text);
        text.setTextAlign(Paint.Align.RIGHT);
        canvas.drawText(ProgressView.time(music.duration), getWidth(), baseline, text);
    }
}
