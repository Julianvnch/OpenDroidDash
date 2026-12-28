package app.opendroiddash.media;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.os.SystemClock;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;

import java.util.Locale;

import app.opendroiddash.R;
import app.opendroiddash.ui.Fonts;
import app.opendroiddash.ui.Palette;

/** Fortschritt mit Zeiten. Lässt die App das Spulen zu, springt Tippen oder Ziehen an eine andere Stelle. */
public final class ProgressView extends View {
    private static final long TICK_MS = 500;
    /** So lange gilt nach dem Spulen die gewählte Stelle, bis die App die neue meldet. */
    private static final long SEEK_HOLD_MS = 1000;
    private static final float BAR_Y_DP = 22;

    private final Paint bar = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float density = getResources().getDisplayMetrics().density;
    private final Runnable tick = this::tick;
    private Track track;
    private int accent;
    private float chosen = -1;
    private boolean dragging;
    private long chosenAt;

    public ProgressView(Context context, AttributeSet attrs) {
        super(context, attrs);
        text.setTypeface(Fonts.regular(context));
        text.setTextSize(24 * density);
        text.setColor(Palette.text(0xCC));
        bar.setStrokeCap(Paint.Cap.ROUND);
    }

    void setAccent(int color) {
        accent = color;
    }

    /** Ohne bekannte Dauer, etwa beim Radio, bleibt der Platz leer. */
    void show(Track shown) {
        if (track == null || !track.sameTitle(shown)) {
            chosen = -1;
            dragging = false;
        }
        track = shown;
        setVisibility(shown.duration > 0 ? VISIBLE : INVISIBLE);
        tick();
    }

    private void tick() {
        removeCallbacks(tick);
        invalidate();
        if (track != null && track.duration > 0) {
            setContentDescription(getResources().getString(R.string.track_position,
                    time(track.position()), time(track.duration)));
            if (track.playing) {
                postDelayed(tick, TICK_MS);
            }
        }
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        removeCallbacks(tick);
    }

    public static String time(long milliseconds) {
        long seconds = milliseconds / 1000;
        return seconds < 3600 ? String.format(Locale.ROOT, "%d:%02d", seconds / 60, seconds % 60)
                : String.format(Locale.ROOT, "%d:%02d:%02d", seconds / 3600, seconds / 60 % 60, seconds % 60);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        if (track == null || track.duration <= 0) {
            return;
        }
        if (!dragging && SystemClock.elapsedRealtime() - chosenAt > SEEK_HOLD_MS) {
            chosen = -1;
        }
        float part = chosen >= 0 ? chosen : track.position() / (float) track.duration;
        float y = BAR_Y_DP * density;
        float knob = (dragging ? 13 : 8) * density;
        float left = 8 * density;
        float right = getWidth() - left;
        float x = left + (right - left) * part;
        bar.setStrokeWidth((dragging ? 9 : 6) * density);
        bar.setColor(Palette.text(0x40));
        canvas.drawLine(left, y, right, y, bar);
        bar.setColor(accent);
        canvas.drawLine(left, y, x, y, bar);
        if (track.canSeek()) {
            bar.setColor(Palette.text());
            canvas.drawCircle(x, y, knob, bar);
        }
        float baseline = y + 40 * density;
        text.setTextAlign(Paint.Align.LEFT);
        canvas.drawText(time((long) (part * track.duration)), 0, baseline, text);
        text.setTextAlign(Paint.Align.RIGHT);
        canvas.drawText(time(track.duration), getWidth(), baseline, text);
    }

    @Override
    @SuppressLint("ClickableViewAccessibility") // Spulen geht nur über die Stelle auf dem Balken.
    public boolean onTouchEvent(MotionEvent event) {
        if (track == null || !track.canSeek()) {
            return false;
        }
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
            case MotionEvent.ACTION_MOVE:
            case MotionEvent.ACTION_UP:
                dragging = event.getActionMasked() != MotionEvent.ACTION_UP;
                chosen = Math.max(0, Math.min(1, (event.getX() - 8 * density) / (getWidth() - 16 * density)));
                chosenAt = SystemClock.elapsedRealtime();
                if (!dragging) {
                    track.seekTo((long) (chosen * track.duration));
                }
                break;
            default:
                dragging = false;
                chosen = -1;
        }
        tick();
        return true;
    }
}
