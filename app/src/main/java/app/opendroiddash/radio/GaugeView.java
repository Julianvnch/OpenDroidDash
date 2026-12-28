package app.opendroiddash.radio;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.util.AttributeSet;
import android.view.MotionEvent;

import java.util.ArrayList;
import java.util.List;

/** Rundinstrument über das ganze UKW-Band. Ziehen am Ring sucht, Tippen auf ein Logo stellt ein. */
public final class GaugeView extends DialView {
    /** Der Ring lässt unten Platz für die Tasten. Winkel ab oben, im Uhrzeigersinn. */
    private static final float REACH = 120;
    private static final float RADIUS = 168;
    private static final float CENTER_Y = 306;
    private static final float LOGO_WIDTH = 108;
    private static final float LOGO_HEIGHT = 46;
    /** Bereich um den Ring, in dem der Finger ihn fasst. */
    private static final float GRIP = 34;

    private final Paint face = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
    private final Paint track = stroke(5, 0x38FFFFFF);
    private final Paint glow = stroke(14, 0);
    private final Paint filled = stroke(5, 0);
    private final Paint tick = stroke(1.5f, 0xFFFFFFFF);
    private final Paint needle = stroke(5, 0xFFFFFFFF);
    private final Paint dot = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint dotEdge = stroke(3, 0xFF000000);
    private final RectF ring = new RectF();
    private final List<RectF> logos = new ArrayList<>();
    private int preview;
    private boolean dragging;

    public GaugeView(Context context, AttributeSet attributes) {
        super(context, attributes);
        dot.setColor(0xFFFFFFFF);
    }

    @Override
    protected void onSizeChanged(int width, int height, int oldWidth, int oldHeight) {
        float x = width / 2f;
        float y = CENTER_Y * dp;
        float radius = RADIUS * dp;
        ring.set(x - radius, y - radius, x + radius, y + radius);
        face.setShader(new RadialGradient(x, y, radius, new int[]{0xFF0B0C0F, 0xFF0B0C0F, 0xFF1B1E24},
                new float[]{0, 0.55f, 1}, Shader.TileMode.CLAMP));
    }

    private static float angle(int khz) {
        return (khz - Frequency.MIN) / (float) (Frequency.MAX - Frequency.MIN) * 2 * REACH - REACH;
    }

    private float x(float angle, float radius) {
        return ring.centerX() + (float) Math.sin(Math.toRadians(angle)) * radius * dp;
    }

    private float y(float angle, float radius) {
        return ring.centerY() - (float) Math.cos(Math.toRadians(angle)) * radius * dp;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        int shown = dragging ? preview : khz;
        canvas.drawCircle(ring.centerX(), ring.centerY(), (RADIUS - 2) * dp, face);
        canvas.drawArc(ring, -90 - REACH, 2 * REACH, false, track);
        if (shown != 0) {
            glow.setColor(accent & 0xFFFFFF | 0x47000000);
            filled.setColor(accent);
            float sweep = angle(shown) + REACH;
            canvas.drawArc(ring, -90 - REACH, sweep, false, glow);
            canvas.drawArc(ring, -90 - REACH, sweep, false, filled);
        }
        for (int f = 88000; f <= Frequency.MAX; f += 500) {
            boolean whole = f % 1000 == 0;
            boolean big = f % 4000 == 0;
            tick.setStrokeWidth((big ? 2.4f : 1.5f) * dp);
            tick.setAlpha(big ? 255 : whole ? 153 : 82);
            line(canvas, angle(f), RADIUS - (big ? 28 : whole ? 20 : 14), RADIUS - 8, tick);
        }
        drawStations(canvas, shown);
        if (shown != 0) {
            line(canvas, angle(shown), RADIUS - 40, RADIUS + 7, needle);
        }
    }

    private void drawStations(Canvas canvas, int shown) {
        logos.clear();
        for (Station station : stations) {
            float angle = angle(station.khz);
            float x = x(angle, RADIUS + 88);
            float y = y(angle, RADIUS + 37);
            RectF box = new RectF(x - LOGO_WIDTH / 2 * dp, y - LOGO_HEIGHT / 2 * dp,
                    x + LOGO_WIDTH / 2 * dp, y + LOGO_HEIGHT / 2 * dp);
            boolean current = station.khz == shown;
            logos.add(current || covered(box) ? new RectF() : box);
            if (current) {
                continue; // Steht groß in der Mitte.
            }
            canvas.drawCircle(x(angle, RADIUS), y(angle, RADIUS), 6 * dp, dot);
            canvas.drawCircle(x(angle, RADIUS), y(angle, RADIUS), 6 * dp, dotEdge);
            if (!logos.get(logos.size() - 1).isEmpty()) {
                LogoImages.draw(getContext(), canvas, station, box, 0.5f, 255);
            }
        }
    }

    /** Liegen zwei Sender zu dicht, bleibt beim zweiten nur der Punkt. */
    private boolean covered(RectF box) {
        for (RectF other : logos) {
            if (RectF.intersects(box, other)) {
                return true;
            }
        }
        return false;
    }

    private void line(Canvas canvas, float angle, float from, float to, Paint paint) {
        canvas.drawLine(x(angle, from), y(angle, from), x(angle, to), y(angle, to), paint);
    }

    @Override
    @SuppressLint("ClickableViewAccessibility") // Vor und Zurück gibt es auch als Tasten.
    public boolean onTouchEvent(MotionEvent event) {
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                for (int i = 0; i < logos.size() && i < stations.size(); i++) {
                    if (!logos.get(i).isEmpty() && logos.get(i).contains(event.getX(), event.getY())) {
                        listener.onTune(stations.get(i).khz);
                        return true;
                    }
                }
                double distance = Math.hypot(event.getX() - ring.centerX(), event.getY() - ring.centerY()) / dp;
                if (Math.abs(distance - RADIUS) > GRIP || !follow(event)) {
                    return false;
                }
                dragging = true;
                claimTouch();
                return true;
            case MotionEvent.ACTION_MOVE:
                if (dragging) {
                    follow(event);
                }
                return true;
            case MotionEvent.ACTION_UP:
                if (dragging) {
                    dragging = false;
                    listener.onTune(preview);
                }
                break;
            default:
                if (dragging) {
                    dragging = false;
                    listener.onPreview(0);
                }
        }
        invalidate();
        return true;
    }

    /** @return false, wenn der Finger in der Lücke unten liegt */
    private boolean follow(MotionEvent event) {
        double angle = Math.toDegrees(Math.atan2(event.getX() - ring.centerX(), ring.centerY() - event.getY()));
        if (Math.abs(angle) > REACH + 6) {
            return false;
        }
        preview = Frequency.round((float) ((angle + REACH) / (2 * REACH) * (Frequency.MAX - Frequency.MIN)
                + Frequency.MIN));
        listener.onPreview(preview);
        invalidate();
        return true;
    }
}
