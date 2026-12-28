package app.opendroiddash.media;

import android.animation.ValueAnimator;
import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.View;
import android.view.animation.DecelerateInterpolator;

import app.opendroiddash.R;

/** Großes Cover mit farbigem Schein. Wischen wechselt den Titel, in der Pause tritt es etwas zurück. */
public final class CoverView extends View {
    interface OnSwipe {
        /** @param direction 1 = nächster, -1 = voriger Titel */
        void onSwipe(int direction);
    }

    private static final long CHANGE_MS = 320;
    private static final float PAUSED_SCALE = 0.92f;
    private static final float SLIDE_DP = 110;
    private static final float SWIPE_DP = 56;
    private static final float SWIPE_DP_PER_SECOND = 500;
    private static final float GLOW_ALPHA = 0.55f;

    private final Paint paint = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.ANTI_ALIAS_FLAG);
    private final RectF box = new RectF();
    private final float density = getResources().getDisplayMetrics().density;
    private final float size = getResources().getDimension(R.dimen.cover_large);
    private Bitmap cover;
    private Bitmap glow;
    private Bitmap oldCover;
    private Bitmap oldGlow;
    /** 0 = altes, 1 = neues Cover. */
    private float change = 1;
    private float oldOffset;
    private int direction;
    private int slide;
    private float scale = 1;
    private boolean playing = true;
    private float drag;
    private float downX;
    private OnSwipe listener;
    private VelocityTracker velocity;
    private ValueAnimator changing;
    private ValueAnimator scaling;
    private ValueAnimator returning;

    public CoverView(Context context, AttributeSet attrs) {
        super(context, attrs);
    }

    void setOnSwipe(OnSwipe listener) {
        this.listener = listener;
    }

    /** Richtung, in der das nächste neue Cover hereinkommt; 0 blendet nur über. */
    void setDirection(int direction) {
        this.direction = direction;
    }

    void show(Bitmap newCover, Bitmap newGlow) {
        boolean first = cover == null;
        oldCover = cover;
        oldGlow = glow;
        oldOffset = drag;
        cover = newCover;
        glow = newGlow;
        stop(returning);
        stop(changing);
        drag = 0;
        int from = direction;
        direction = 0;
        if (first) {
            invalidate();
            return;
        }
        change = 0;
        changing = animate(0, 1, CHANGE_MS, value -> {
            change = value;
            if (value == 1) {
                oldCover = null;
                oldGlow = null;
            }
        });
        slide = from;
    }

    void setPlaying(boolean nowPlaying) {
        if (playing != nowPlaying) {
            playing = nowPlaying;
            stop(scaling);
            scaling = animate(scale, playing ? 1 : PAUSED_SCALE, 260, value -> scale = value);
        }
    }

    private interface Value {
        void set(float value);
    }

    private ValueAnimator animate(float from, float to, long duration, Value target) {
        ValueAnimator animator = ValueAnimator.ofFloat(from, to).setDuration(duration);
        animator.setInterpolator(new DecelerateInterpolator(1.6f));
        animator.addUpdateListener(animation -> {
            target.set((float) animation.getAnimatedValue());
            invalidate();
        });
        animator.start();
        return animator;
    }

    private static void stop(ValueAnimator animator) {
        if (animator != null) {
            animator.cancel();
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float way = SLIDE_DP * density;
        if (oldCover != null) {
            draw(canvas, oldCover, oldGlow, oldOffset - slide * way * change, 1 - change);
        }
        if (cover != null) {
            draw(canvas, cover, glow, drag + slide * way * (1 - change),
                    change * (1 - Math.min(0.5f, Math.abs(drag) / (3 * way))));
        }
    }

    private void draw(Canvas canvas, Bitmap picture, Bitmap shine, float offset, float alpha) {
        float half = size * scale / 2;
        float x = getWidth() / 2f + offset;
        float y = getHeight() / 2f;
        if (shine != null) {
            float outer = half * (1 + 2 * CoverLight.GLOW_MARGIN);
            paint.setAlpha(Math.round(255 * alpha * GLOW_ALPHA));
            box.set(x - outer, y - outer, x + outer, y + outer);
            canvas.drawBitmap(shine, null, box, paint);
        }
        paint.setAlpha(Math.round(255 * alpha));
        box.set(x - half, y - half, x + half, y + half);
        // Beim Wischen nicht über die Symbolleiste links der Seite.
        canvas.save();
        canvas.clipRect(-getLeft(), -getTop(), getRootView().getWidth(), getRootView().getHeight());
        canvas.drawBitmap(picture, null, box, paint);
        canvas.restore();
    }

    @Override
    @SuppressLint("ClickableViewAccessibility") // Für alles, was Wischen auslöst, gibt es auch Tasten.
    public boolean onTouchEvent(MotionEvent event) {
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downX = event.getX();
                velocity = VelocityTracker.obtain();
                velocity.addMovement(event);
                stop(returning);
                return true;
            case MotionEvent.ACTION_MOVE:
                velocity.addMovement(event);
                drag = event.getX() - downX;
                invalidate();
                return true;
            case MotionEvent.ACTION_UP:
                velocity.computeCurrentVelocity(1000);
                float speed = velocity.getXVelocity() / density;
                boolean far = Math.abs(drag) > SWIPE_DP * density;
                boolean fast = Math.abs(speed) > SWIPE_DP_PER_SECOND && speed * drag > 0;
                if (listener != null && (far || fast)) {
                    listener.onSwipe(drag < 0 ? 1 : -1);
                }
                release();
                return true;
            default:
                release();
                return true;
        }
    }

    /** Kommt der neue Titel, übernimmt {@link #show} von der jetzigen Stelle aus. */
    private void release() {
        velocity.recycle();
        returning = animate(drag, 0, CHANGE_MS, value -> drag = value);
    }
}
