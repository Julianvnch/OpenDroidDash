package app.opendroiddash.sound;

import android.animation.ValueAnimator;
import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Shader;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;

import java.util.Arrays;

import app.opendroiddash.ui.Fonts;
import app.opendroiddash.ui.Palette;
import app.opendroiddash.util.Words;

/** Klangkurve mit fünf Reglern. Ziehen irgendwo in einer Spalte bewegt ihren Regler. */
public final class CurveView extends View {
    interface Listener {
        /** @param done false, solange der Finger noch zieht */
        void onChanged(float[] gains, boolean done);
    }

    private static final float TOP_DP = 48;
    private static final float BOTTOM_DP = 44;
    private static final float STEP_DP = 4;
    private static final long MOVE_MS = 260;

    private final float density = getResources().getDisplayMetrics().density;
    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint grid = new Paint();
    private final Paint glow = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint area = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
    private final Paint knob = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final Path below = new Path();
    private float[] gains = new float[Curve.COUNT];
    private float[] shown = new float[Curve.COUNT];
    private ValueAnimator move;
    private Listener listener;
    private int accent = 0xFFFFFFFF;
    private boolean active;
    private int held = -1;
    private float downY;
    private float downGain;

    public CurveView(Context context, AttributeSet attributes) {
        super(context, attributes);
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeWidth(4 * density);
        line.setStrokeCap(Paint.Cap.ROUND);
        glow.setStyle(Paint.Style.STROKE);
        glow.setStrokeCap(Paint.Cap.ROUND);
        grid.setStrokeWidth(Math.max(1, density));
        text.setTextAlign(Paint.Align.CENTER);
        text.setTextSize(24 * density);
    }

    void setUp(int accent, Listener listener) {
        this.accent = accent;
        this.listener = listener;
    }

    void setActive(boolean active) {
        if (this.active != active) {
            this.active = active;
            invalidate();
        }
    }

    void show(float[] gains, boolean active) {
        this.active = active;
        this.gains = gains.clone();
        describe();
        if (move != null) {
            move.cancel();
        }
        if (Arrays.equals(shown, gains) || !isLaidOut()) {
            shown = gains.clone();
            invalidate();
            return;
        }
        float[] from = shown.clone();
        move = ValueAnimator.ofFloat(0, 1).setDuration(MOVE_MS);
        move.addUpdateListener(animator -> {
            float part = (float) animator.getAnimatedValue();
            for (int i = 0; i < Curve.COUNT; i++) {
                shown[i] = from[i] + (this.gains[i] - from[i]) * part;
            }
            invalidate();
        });
        move.start();
    }

    private void describe() {
        StringBuilder description = new StringBuilder();
        for (int i = 0; i < Curve.COUNT; i++) {
            description.append(i == 0 ? "" : ", ").append(frequency(i)).append(' ').append(gain(gains[i])).append(" dB");
        }
        setContentDescription(description);
    }

    private static String frequency(int index) {
        int hertz = Curve.HERTZ[index];
        return hertz < 1000 ? hertz + " Hz"
                : Words.format(hertz % 1000 == 0 ? "%.0f kHz" : "%.1f kHz", hertz / 1000f);
    }

    private static String gain(float gain) {
        int whole = Math.round(gain);
        return whole > 0 ? "+" + whole : whole < 0 ? "−" + -whole : "0";
    }

    private float x(float position) {
        float column = getWidth() / (float) Curve.COUNT;
        return column * (position + 0.5f);
    }

    private float y(float gain) {
        float top = TOP_DP * density;
        float bottom = getHeight() - BOTTOM_DP * density;
        return (top + bottom) / 2 - gain / Curve.MAX_DB * (bottom - top) / 2;
    }

    @Override
    protected void onSizeChanged(int width, int height, int oldWidth, int oldHeight) {
        int color = accent & 0xFFFFFF;
        area.setShader(new LinearGradient(0, y(Curve.MAX_DB), 0, y(-Curve.MAX_DB),
                0x66000000 | color, color, Shader.TileMode.CLAMP));
    }

    @Override
    protected void onDraw(Canvas canvas) {
        for (int gain = -Curve.MAX_DB; gain <= Curve.MAX_DB; gain += 6) {
            grid.setColor(Palette.text(gain == 0 ? 0x40 : 0x14));
            canvas.drawLine(0, y(gain), getWidth(), y(gain), grid);
        }
        path.rewind();
        float column = getWidth() / (float) Curve.COUNT;
        for (float x = 0; ; x = Math.min(getWidth(), x + STEP_DP * density)) {
            float y = y(Curve.at(shown, x / column - 0.5f));
            if (x == 0) {
                path.moveTo(x, y);
            } else {
                path.lineTo(x, y);
            }
            if (x >= getWidth()) {
                break;
            }
        }
        if (active) {
            below.set(path);
            below.lineTo(getWidth(), y(-Curve.MAX_DB));
            below.lineTo(0, y(-Curve.MAX_DB));
            below.close();
            canvas.drawPath(below, area);
            glow.setColor(0x14000000 | accent & 0xFFFFFF);
            for (int width = 9; width <= 24; width += 5) { // Schein aus Streifen, echte Unschärfe wäre im Radio zu langsam.
                glow.setStrokeWidth(width * density);
                canvas.drawPath(path, glow);
            }
        }
        line.setColor(active ? accent : Palette.text(0x66));
        canvas.drawPath(path, line);
        for (int i = 0; i < Curve.COUNT; i++) {
            drawKnob(canvas, i);
        }
    }

    private void drawKnob(Canvas canvas, int index) {
        float x = x(index);
        float y = y(shown[index]);
        float radius = (index == held ? 18 : 14) * density;
        knob.setColor(active ? Palette.text() : 0xFF8A8D92);
        canvas.drawCircle(x, y, radius, knob);
        knob.setColor(!active ? 0xFF3A3D42 : accent == Palette.text() ? Palette.surface() : accent);
        canvas.drawCircle(x, y, radius * 0.42f, knob);
        text.setTypeface(Fonts.medium(getContext()));
        text.setColor(active ? Palette.text() : Palette.secondary());
        canvas.drawText(gain(shown[index]), x, y - radius - 9 * density, text);
        text.setTypeface(Fonts.regular(getContext()));
        text.setColor(Palette.secondary());
        canvas.drawText(frequency(index), x, getHeight() - 10 * density, text);
    }

    @Override
    @SuppressLint("ClickableViewAccessibility") // Einstellen geht nur über die Stelle des Fingers.
    public boolean onTouchEvent(MotionEvent event) {
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                if (move != null) {
                    move.end();
                }
                held = Math.max(0, Math.min(Curve.COUNT - 1, (int) (event.getX() * Curve.COUNT / getWidth())));
                downY = event.getY();
                downGain = gains[held];
                invalidate();
                return true;
            case MotionEvent.ACTION_MOVE:
                drag(event.getY(), false);
                return true;
            case MotionEvent.ACTION_UP:
                drag(event.getY(), true);
                break;
            case MotionEvent.ACTION_CANCEL:
                listener.onChanged(gains.clone(), true);
                break;
            default:
                return true;
        }
        held = -1;
        invalidate();
        return true;
    }

    /** Der Regler folgt dem Weg des Fingers und springt nicht zu ihm hin. */
    private void drag(float y, boolean done) {
        float perDb = y(0) - y(1);
        float gain = Curve.limit(downGain + (downY - y) / perDb);
        if (gain != gains[held]) {
            gains[held] = shown[held] = gain;
            describe();
            listener.onChanged(gains.clone(), done);
        } else if (done && gain != downGain) {
            listener.onChanged(gains.clone(), true);
        }
    }
}
