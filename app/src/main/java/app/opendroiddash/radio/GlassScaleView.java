package app.opendroiddash.radio;

import android.animation.ValueAnimator;
import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.animation.DecelerateInterpolator;

import java.util.ArrayList;
import java.util.List;

import app.opendroiddash.ui.Fonts;

/** Beleuchtete Glasskala alter Autoradios mit Sendernamen und wanderndem Zeiger. */
public final class GlassScaleView extends DialView {
    private static final int IVORY = 0xFFF1EFE6;
    private static final float FRAME = 5;
    private static final float EDGE = 45;
    private static final float[] ROWS = {58, 104};
    private static final long MOVE_MS = 420;

    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
    private final Paint line = stroke(1.2f, IVORY);
    private final Paint pointer = stroke(4, 0);
    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF box = new RectF();
    private final RectF glass = new RectF();
    private final Path shine = new Path();
    private final Path glassShape = new Path();
    private Shader frame;
    private Shader ground;
    private Shader reflex;
    private int glow;
    private Shader glowShader;
    private final List<Label> labels = new ArrayList<>();
    private float shown;
    private boolean dragging;
    private ValueAnimator move;

    /** Name eines Senders auf dem Glas. */
    private static final class Label {
        String text;
        float line;
        float left;
        float right;
        int row;
        boolean current;
    }

    public GlassScaleView(Context context, AttributeSet attributes) {
        super(context, attributes);
        text.setTypeface(Fonts.medium(context));
    }

    /** Hintergrundlicht in der Farbe des Senders. */
    void setGlow(int color) {
        if (glow != color) {
            glow = color;
            glowShader = null;
            invalidate();
        }
    }

    @Override
    protected void onSizeChanged(int width, int height, int oldWidth, int oldHeight) {
        box.set(0, 0, width, height);
        glass.set(box);
        glass.inset(FRAME * dp, FRAME * dp);
        frame = new LinearGradient(0, 0, 0, height, new int[]{0xFF8D929B, 0xFF2A2D33, 0xFF1A1C20, 0xFF6A6F78},
                new float[]{0, 0.12f, 0.88f, 1}, Shader.TileMode.CLAMP);
        ground = new LinearGradient(0, 0, 0, height, 0xFF0C0D10, 0xFF17191D, Shader.TileMode.CLAMP);
        reflex = new LinearGradient(0, 0, 0, height * 0.5f, 0x24FFFFFF, 0x08FFFFFF, Shader.TileMode.CLAMP);
        glassShape.reset();
        glassShape.addRoundRect(glass, 8 * dp, 8 * dp, Path.Direction.CW);
        shine.reset();
        shine.moveTo(0, 0);
        shine.lineTo(width, 0);
        shine.lineTo(width, height * 0.1f);
        shine.lineTo(0, height * 0.52f);
        shine.close();
        glowShader = null;
        arrange();
    }

    @Override
    void onChanged(List<Station> before) {
        arrange();
        if (khz != 0 && !dragging) {
            if (move != null) {
                move.cancel();
            }
            if (shown == 0) {
                shown = khz;
                return;
            }
            move = ValueAnimator.ofFloat(shown, khz).setDuration(MOVE_MS);
            move.setInterpolator(new DecelerateInterpolator(2));
            move.addUpdateListener(animation -> {
                shown = (float) animation.getAnimatedValue();
                invalidate();
            });
            move.start();
        }
    }

    /** Während am Knopf gedreht wird, folgt der Zeiger sofort. */
    void preview(int khz) {
        if (move != null) {
            move.cancel();
        }
        shown = khz;
        invalidate();
    }

    private float x(float khz) {
        return EDGE * dp + (getWidth() - 2 * EDGE * dp) * (khz - Frequency.MIN) / (Frequency.MAX - Frequency.MIN);
    }

    /** Verteilt die Namen auf zwei Reihen, rechts oder links ihrer Linie, möglichst ohne Überschneidung. */
    private void arrange() {
        labels.clear();
        if (getWidth() == 0) {
            return;
        }
        text.setTextSize(26 * dp);
        for (Station station : stations) {
            Label best = null;
            float bestCost = Float.MAX_VALUE;
            for (int option = 0; option < 4; option++) {
                Label label = new Label();
                label.text = station.label();
                label.current = station.khz == khz;
                label.line = x(station.khz);
                label.row = option % 2;
                float width = text.measureText(label.text);
                boolean before = option >= 2;
                label.left = before ? label.line - 9 * dp - width : label.line + 9 * dp;
                label.right = label.left + width;
                float cost = cost(label) + option * 0.1f;
                if (cost < bestCost) {
                    bestCost = cost;
                    best = label;
                }
            }
            labels.add(best);
        }
    }

    private float cost(Label label) {
        float cost = label.left < glass.left + 6 * dp || label.right > glass.right - 6 * dp ? 1000 : 0;
        if (khz != 0 && !label.current && label.left < x(khz) && label.right > x(khz)) {
            cost += 50;
        }
        for (Label other : labels) {
            boolean overlap = label.left < other.right + 8 * dp && label.right > other.left - 8 * dp;
            if (overlap && label.row == other.row) {
                cost += 100;
            }
            // Die Linie der oberen Reihe läuft durch die untere.
            Label upper = label.row == 0 ? label : other;
            Label lower = label.row == 0 ? other : label;
            if (label.row != other.row && upper.line > lower.left && upper.line < lower.right) {
                cost += 10;
            }
        }
        return cost;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        fill.setShader(frame);
        canvas.drawRoundRect(box, 12 * dp, 12 * dp, fill);
        canvas.save();
        canvas.clipPath(glassShape);
        fill.setShader(ground);
        canvas.drawRect(glass, fill);
        if (glow != 0) {
            if (glowShader == null) {
                glowShader = StationCard.glow(glow, 0x66, getWidth() * 0.5f, getHeight() * 1.04f,
                        getWidth() * 0.62f, getHeight() * 0.86f);
            }
            fill.setShader(glowShader);
            canvas.drawRect(glass, fill);
        }
        drawScale(canvas);
        drawNames(canvas);
        if (shown != 0) {
            float x = x(shown);
            pointer.setColor(0x80000000);
            canvas.drawLine(x + 3 * dp, 0, x + 3 * dp, getHeight(), pointer);
            pointer.setColor(accent);
            canvas.drawLine(x, 0, x, getHeight(), pointer);
        }
        fill.setShader(reflex);
        canvas.drawPath(shine, fill);
        canvas.restore();
    }

    private void drawScale(Canvas canvas) {
        float base = getHeight() - 42 * dp;
        for (int f = Frequency.MIN; f <= Frequency.MAX; f += 250) {
            boolean whole = f % 1000 == 0;
            line.setStrokeWidth((whole ? 2 : 1.2f) * dp);
            line.setAlpha(whole ? 242 : 128);
            canvas.drawLine(x(f), base - (whole ? 16 : 10) * dp, x(f), base, line);
        }
        text.setTextSize(24 * dp);
        text.setTextAlign(Paint.Align.CENTER);
        text.setColor(IVORY);
        for (int f = 88000; f <= Frequency.MAX; f += 4000) {
            canvas.drawText(String.valueOf(f / 1000), x(f), base + 27 * dp, text);
        }
        text.setTextAlign(Paint.Align.LEFT);
    }

    private void drawNames(Canvas canvas) {
        text.setTextSize(26 * dp);
        line.setStrokeWidth(dp);
        line.setAlpha(72);
        for (Label label : labels) {
            float y = ROWS[label.row] * dp;
            if (!label.current) {
                canvas.drawLine(label.line, y - 18 * dp, label.line, getHeight() - 66 * dp, line);
            }
            text.setColor(label.current ? 0xFFFFFFFF : IVORY & 0xFFFFFF | 0xB8000000);
            canvas.drawText(label.text, label.left, y, text);
        }
    }

    @Override
    @SuppressLint("ClickableViewAccessibility") // Vor und Zurück gibt es auch über den Knopf.
    public boolean onTouchEvent(MotionEvent event) {
        float x = event.getX();
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                for (int i = 0; i < labels.size(); i++) {
                    Label label = labels.get(i);
                    float y = ROWS[label.row] * dp;
                    if (x > label.left - 10 * dp && x < label.right + 10 * dp
                            && event.getY() > y - 34 * dp && event.getY() < y + 14 * dp) {
                        listener.onTune(stations.get(i).khz);
                        return true;
                    }
                }
                dragging = true;
                claimTouch();
                follow(x);
                return true;
            case MotionEvent.ACTION_MOVE:
                if (dragging) {
                    follow(x);
                }
                return true;
            case MotionEvent.ACTION_UP:
                if (dragging) {
                    dragging = false;
                    listener.onTune(Frequency.round(shown));
                }
                return true;
            default:
                if (dragging) {
                    dragging = false;
                    listener.onPreview(0);
                }
                return true;
        }
    }

    private void follow(float x) {
        int target = Frequency.round(Frequency.MIN + (x - EDGE * dp) / (getWidth() - 2 * EDGE * dp)
                * (Frequency.MAX - Frequency.MIN));
        preview(target);
        listener.onPreview(target);
    }
}
