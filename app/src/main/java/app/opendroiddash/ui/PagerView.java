package app.opendroiddash.ui;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.annotation.SuppressLint;
import android.content.Context;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.animation.DecelerateInterpolator;
import android.widget.FrameLayout;

/** Blättert waagerecht: Die Seite folgt dem Finger, die nächste rückt nach. Kommt mit zwei Ansichten aus. */
public final class PagerView extends FrameLayout {
    public interface Pages {
        /** Füllt eine der beiden Ansichten mit dem Inhalt einer Seite. */
        void bind(View view, int page);

        void onPageChanged(int page, int count);
    }

    /** Ab diesem Anteil der Breite wird umgeblättert, bei schnellem Wischen schon früher. */
    private static final float FAR = 1 / 6f;
    private static final float FAST_DP_PER_SECOND = 400;
    /** Am ersten und letzten Rand gibt die Seite nur etwas nach. */
    private static final float RESISTANCE = 0.25f;
    private static final long SETTLE_MS = 260;

    private final int slop;
    private Pages pages;
    private View current;
    private View other;
    private int page;
    private int count = 1;
    private int otherPage = -1;
    private float offset;

    private VelocityTracker velocity;
    private ValueAnimator settling;
    private float downX;
    private float downY;
    private boolean dragging;

    public PagerView(Context context, AttributeSet attrs) {
        super(context, attrs);
        slop = ViewConfiguration.get(context).getScaledPagingTouchSlop();
    }

    public void setUp(View first, View second, Pages pages) {
        this.pages = pages;
        current = first;
        other = second;
        other.setVisibility(INVISIBLE);
        addView(first);
        addView(second);
    }

    /** Zeigt eine Seite sofort, auch nach geändertem Inhalt. */
    public void show(int target, int count) {
        stopSettling();
        dragging = false;
        this.count = count;
        page = Math.max(0, Math.min(target, count - 1));
        pages.bind(current, page);
        hideOther();
        moveTo(0);
        pages.onPageChanged(page, count);
    }

    public void turnBy(int direction) {
        stopSettling();
        if (!dragging && exists(page + direction)) {
            prepare(page + direction);
            settleOn(direction);
        }
    }

    @Override
    public boolean onInterceptTouchEvent(MotionEvent event) {
        if (event.getActionMasked() == MotionEvent.ACTION_DOWN) {
            // Ein Tipp auf die noch rollende Seite soll keine App starten.
            boolean moving = Math.abs(offset) > slop;
            begin(event);
            return moving;
        }
        return follow(event);
    }

    @Override
    @SuppressLint("ClickableViewAccessibility") // Zum Blättern gibt es auch die Pfeiltasten.
    public boolean onTouchEvent(MotionEvent event) {
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                return true; // Begonnen hat das Wischen schon in onInterceptTouchEvent.
            case MotionEvent.ACTION_UP:
                release(true);
                return true;
            case MotionEvent.ACTION_CANCEL:
                release(false);
                return true;
            default:
                follow(event);
                return true;
        }
    }

    private void begin(MotionEvent event) {
        stopSettling();
        dragging = false;
        downX = event.getX();
        downY = event.getY();
        if (velocity == null) {
            velocity = VelocityTracker.obtain();
        }
        velocity.clear();
        velocity.addMovement(event);
    }

    /** @return true, sobald die Bewegung ein Wischen ist */
    private boolean follow(MotionEvent event) {
        if (event.getActionMasked() != MotionEvent.ACTION_MOVE || velocity == null) {
            return dragging;
        }
        velocity.addMovement(event);
        float distance = event.getX() - downX;
        if (!dragging) {
            if (Math.abs(distance) < slop
                    || Math.abs(distance) < Math.abs(event.getY() - downY)) {
                return false;
            }
            dragging = true;
            downX = event.getX();
            distance = 0;
        }
        int neighbour = page + (distance < 0 ? 1 : -1);
        if (distance == 0 || !exists(neighbour)) {
            hideOther();
            moveTo(distance * RESISTANCE);
        } else {
            prepare(neighbour);
            moveTo(distance);
        }
        return true;
    }

    private void release(boolean finished) {
        if (!dragging) {
            return;
        }
        dragging = false;
        velocity.computeCurrentVelocity(1000);
        float speed = velocity.getXVelocity() / getResources().getDisplayMetrics().density;
        int direction = offset < 0 ? 1 : -1;
        boolean far = Math.abs(offset) > getWidth() * FAR;
        boolean fast = Math.abs(speed) > FAST_DP_PER_SECOND;
        // Zurückgeschoben und losgelassen heißt: doch nicht blättern.
        boolean backwards = fast && speed * offset < 0;
        if (finished && otherPage >= 0 && (far || fast) && !backwards) {
            settleOn(direction);
        } else {
            settle();
        }
    }

    /** Macht die schon vorbereitete Nachbarseite zur aktuellen und lässt sie ausrollen. */
    private void settleOn(int direction) {
        View old = current;
        current = other;
        other = old;
        otherPage = page;
        page += direction;
        offset += direction * getWidth();
        pages.onPageChanged(page, count);
        settle();
    }

    private void settle() {
        current.setLayerType(LAYER_TYPE_HARDWARE, null);
        other.setLayerType(LAYER_TYPE_HARDWARE, null);
        settling = ValueAnimator.ofFloat(offset, 0);
        settling.setDuration(SETTLE_MS);
        settling.setInterpolator(new DecelerateInterpolator(2));
        settling.addUpdateListener(animation -> moveTo((float) animation.getAnimatedValue()));
        settling.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator animation) {
                settling = null;
                moveTo(0);
                hideOther();
                current.setLayerType(LAYER_TYPE_NONE, null);
                other.setLayerType(LAYER_TYPE_NONE, null);
            }
        });
        settling.start();
    }

    private void stopSettling() {
        if (settling != null) {
            settling.end();
        }
    }

    private void prepare(int target) {
        if (otherPage != target) {
            otherPage = target;
            pages.bind(other, target);
            other.setVisibility(VISIBLE);
        }
    }

    private void hideOther() {
        otherPage = -1;
        other.setVisibility(INVISIBLE);
    }

    private void moveTo(float offset) {
        this.offset = offset;
        current.setTranslationX(offset);
        other.setTranslationX(offset + (otherPage > page ? getWidth() : -getWidth()));
    }

    private boolean exists(int target) {
        return target >= 0 && target < count;
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        stopSettling();
        if (velocity != null) {
            velocity.recycle();
            velocity = null;
        }
    }
}
