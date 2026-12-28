package app.opendroiddash.radio;

import android.animation.ValueAnimator;
import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.animation.DecelerateInterpolator;

import java.util.List;

import app.opendroiddash.ui.Fonts;
import app.opendroiddash.ui.Palette;

/** Frequenzband zum Ziehen: Der Zeiger steht, das Band wandert. Tippen auf ein Logo stellt den Sender ein. */
public final class ScaleView extends DialView {
    private static final float DP_PER_MHZ = 104;
    private static final float LOGO_WIDTH = 112;
    private static final float LOGO_HEIGHT = 46;
    private static final long MOVE_MS = 380;
    /** Ein geschobenes Band läuft noch so viele Sekunden weiter. */
    private static final float FLING_SECONDS = 0.25f;
    /** So nah rastet ein auslaufendes Band auf einem Sender ein. */
    private static final int CATCH_KHZ = 300;

    private final Paint tick = stroke(1.4f, Palette.text());
    private final Paint pointer = stroke(5, 0);
    private final Paint dot = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint number = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF box = new RectF();
    /** Frequenz unter dem Zeiger, während der Bewegung auch zwischen den Schritten. */
    private float center;
    private boolean dragging;
    private float lastX;
    private float downX;
    private ValueAnimator move;
    private VelocityTracker velocity;

    public ScaleView(Context context, AttributeSet attributes) {
        super(context, attributes);
        dot.setColor(Palette.text());
        number.setTypeface(Fonts.regular(context));
        number.setTextSize(25 * dp);
        number.setTextAlign(Paint.Align.CENTER);
        number.setColor(Palette.secondary());
    }

    @Override
    void onChanged(List<Station> before) {
        if (!dragging && khz != 0) {
            moveTo(khz);
        }
    }

    private void moveTo(int target) {
        if (move != null) {
            move.cancel();
        }
        if (center == 0) {
            center = target;
            return;
        }
        move = ValueAnimator.ofFloat(center, target).setDuration(MOVE_MS);
        move.setInterpolator(new DecelerateInterpolator(2));
        move.addUpdateListener(animation -> {
            center = (float) animation.getAnimatedValue();
            invalidate();
        });
        move.start();
    }

    private float x(float khz) {
        return getWidth() / 2f + (khz - center) / 1000 * DP_PER_MHZ * dp;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        if (center == 0) {
            return;
        }
        float base = getHeight() - 46 * dp;
        float half = getWidth() / 2f;
        int reach = Math.round(half / (DP_PER_MHZ * dp) * 1000);
        int first = Math.max(Frequency.MIN, (Math.round(center) - reach) / 100 * 100);
        int last = Math.min(Frequency.MAX, Math.round(center) + reach);
        for (int f = first; f <= last; f += 100) {
            float x = x(f);
            float near = clamp((1 - Math.abs(x - half) / half) * 1.6f, 0, 1);
            boolean whole = f % 1000 == 0;
            tick.setStrokeWidth((whole ? 2 : 1.4f) * dp);
            tick.setAlpha(Math.round((whole ? 242 : 128) * near));
            canvas.drawLine(x, base - (whole ? 40 : f % 500 == 0 ? 26 : 14) * dp, x, base, tick);
            if (whole) {
                number.setAlpha(Math.round(255 * near));
                canvas.drawText(String.valueOf(f / 1000), x, base + 34 * dp, number);
            }
        }
        float free = Float.NEGATIVE_INFINITY;
        for (Station station : stations) {
            float x = x(station.khz);
            if (Math.abs(x - half) < 30 * dp || x < 0 || x > getWidth()) {
                continue; // Der eingestellte Sender steht groß darüber.
            }
            canvas.drawCircle(x, base - 56 * dp, 4.5f * dp, dot);
            place(x, base);
            if (box.left > free) { // Liegen zwei zu dicht, bleibt beim zweiten nur der Punkt.
                int alpha = Math.round(255 * clamp(Math.abs(x - half) / (70 * dp), 0.25f, 1));
                LogoImages.draw(getContext(), canvas, station, box, 0.5f, alpha);
                free = box.right + 6 * dp;
            }
        }
        pointer.setColor(accent);
        canvas.drawLine(half, base - 98 * dp, half, base + 2 * dp, pointer);
    }

    private void place(float x, float base) {
        box.set(x - LOGO_WIDTH / 2 * dp, base - 116 * dp, x + LOGO_WIDTH / 2 * dp, base - (116 - LOGO_HEIGHT) * dp);
    }

    @Override
    @SuppressLint("ClickableViewAccessibility") // Vor und Zurück gibt es auch als Tasten.
    public boolean onTouchEvent(MotionEvent event) {
        if (center == 0) {
            return false;
        }
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                if (move != null) {
                    move.cancel();
                }
                velocity = VelocityTracker.obtain();
                velocity.addMovement(event);
                downX = event.getX();
                lastX = downX;
                return true;
            case MotionEvent.ACTION_MOVE:
                velocity.addMovement(event);
                if (!dragging && Math.abs(event.getX() - downX) < slop) {
                    return true;
                }
                if (!dragging) {
                    dragging = true;
                    claimTouch();
                }
                center = clamp(center - (event.getX() - lastX) / (DP_PER_MHZ * dp) * 1000,
                        Frequency.MIN, Frequency.MAX);
                lastX = event.getX();
                listener.onPreview(Frequency.round(center));
                invalidate();
                return true;
            case MotionEvent.ACTION_UP:
                velocity.addMovement(event);
                velocity.computeCurrentVelocity(1000);
                if (dragging) {
                    tune(landing(velocity.getXVelocity()));
                } else {
                    tap(event.getX());
                }
                break;
            default:
                if (khz != 0) {
                    moveTo(khz);
                    listener.onPreview(0);
                }
        }
        dragging = false;
        if (velocity != null) {
            velocity.recycle();
            velocity = null;
        }
        return true;
    }

    private int landing(float speed) {
        float run = speed * FLING_SECONDS / (DP_PER_MHZ * dp) * 1000;
        int target = Frequency.round(clamp(center - run, Frequency.MIN, Frequency.MAX));
        if (Math.abs(run) > 500) {
            for (Station station : stations) {
                if (Math.abs(station.khz - target) <= CATCH_KHZ) {
                    return station.khz;
                }
            }
        }
        return target;
    }

    private void tap(float x) {
        float base = getHeight() - 46 * dp;
        for (Station station : stations) {
            place(x(station.khz), base);
            if (x >= box.left && x <= box.right) {
                tune(station.khz);
                return;
            }
        }
        moveTo(khz == 0 ? Frequency.round(center) : khz);
    }

    private void tune(int target) {
        moveTo(target);
        listener.onTune(target);
    }
}
