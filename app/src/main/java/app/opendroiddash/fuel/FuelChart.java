package app.opendroiddash.fuel;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.util.AttributeSet;
import android.view.View;

import java.util.ArrayList;
import java.util.List;

import app.opendroiddash.ui.Fonts;
import app.opendroiddash.ui.Palette;
import app.opendroiddash.util.Words;

/** Verbrauch der letzten Tankfüllungen als Balken, der Durchschnitt als gestrichelte Linie. */
public final class FuelChart extends View {
    private static final int MAX_BARS = 8;

    private final float dp = getResources().getDisplayMetrics().density;
    private final List<Double> values = new ArrayList<>();
    private final Paint bar = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint label = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF box = new RectF();
    private double average;
    private int accent;

    public FuelChart(Context context, AttributeSet attributes) {
        super(context, attributes);
        label.setColor(Palette.text());
        label.setTypeface(Fonts.regular(context));
        label.setTextSize(24 * dp);
        label.setTextAlign(Paint.Align.CENTER);
        line.setColor(Palette.text(0x80));
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeWidth(1.5f * dp);
        line.setPathEffect(new DashPathEffect(new float[]{6 * dp, 6 * dp}, 0));
    }

    void show(FuelBook book, int accent) {
        values.clear();
        for (int i = book.entries.size() - 1; i >= 0 && values.size() < MAX_BARS; i--) {
            if (book.consumption(i) > 0) {
                values.add(0, book.consumption(i));
            }
        }
        average = book.averageConsumption();
        this.accent = accent;
        setShader();
        invalidate();
    }

    @Override
    protected void onSizeChanged(int width, int height, int oldWidth, int oldHeight) {
        setShader();
    }

    private void setShader() {
        bar.setShader(new LinearGradient(0, 0, 0, Math.max(getHeight(), 1), accent,
                0x59000000 | accent & 0xFFFFFF, Shader.TileMode.CLAMP));
    }

    @Override
    protected void onDraw(Canvas canvas) {
        double highest = average;
        for (double value : values) {
            highest = Math.max(highest, value);
        }
        if (highest <= 0) {
            return;
        }
        float slot = getWidth() / (float) MAX_BARS;
        // Etwas Luft, damit die Linie auch ganz oben vollständig zu sehen ist.
        float space = getHeight() - 2 * dp;
        for (int i = 0; i < values.size(); i++) {
            float top = getHeight() - (float) (values.get(i) / highest) * space;
            float middle = slot * (i + 0.5f);
            box.set(middle - slot * 0.32f, top, middle + slot * 0.32f, getHeight());
            canvas.drawRoundRect(box, 5 * dp, 5 * dp, bar);
            canvas.drawText(Words.format("%.1f", values.get(i)), middle, getHeight() - 12 * dp, label);
        }
        if (values.size() > 1) {
            float y = getHeight() - (float) (average / highest) * space;
            canvas.drawLine(0, y, slot * values.size(), y, line);
        }
    }
}
