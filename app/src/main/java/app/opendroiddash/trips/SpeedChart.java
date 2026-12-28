package app.opendroiddash.trips;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Shader;
import android.util.AttributeSet;
import android.view.View;

import java.text.SimpleDateFormat;
import java.util.Date;

import app.opendroiddash.ui.Fonts;
import app.opendroiddash.ui.Palette;
import app.opendroiddash.util.Words;

/** Tempo über die Zeit. */
public final class SpeedChart extends View {
    private static final float LABEL_WIDTH_DP = 46;
    private static final float LABEL_HEIGHT_DP = 28;

    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint grid = new Paint();
    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint area = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
    private final float density = getResources().getDisplayMetrics().density;
    private Trip trip;
    private int accent;

    public SpeedChart(Context context, AttributeSet attrs) {
        super(context, attrs);
        text.setColor(Palette.secondary());
        text.setTextSize(20 * density);
        text.setTypeface(Fonts.regular(context));
        grid.setColor(Palette.text(0x26));
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeWidth(2.5f * density);
        line.setStrokeJoin(Paint.Join.ROUND);
    }

    void show(Trip trip, int accent) {
        this.trip = trip;
        this.accent = accent;
        invalidate();
    }

    /** Zwei Hilfslinien, die obere nahe am Höchsttempo. */
    static int step(int maxKmh) {
        for (int step : new int[]{15, 25, 30, 40, 50, 60, 75}) {
            if (maxKmh <= step * 2.3) {
                return step;
            }
        }
        return 100;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        if (trip == null || trip.size < 2) {
            return;
        }
        float left = LABEL_WIDTH_DP * density;
        float bottom = getHeight() - LABEL_HEIGHT_DP * density;
        float top = 8 * density;
        int step = step(trip.maxKmh);
        float perKmh = (bottom - top) / Math.max(step * 2.1f, trip.maxKmh * 1.05f);
        text.setTextAlign(Paint.Align.RIGHT);
        for (int i = 0; i <= 2; i++) {
            float y = bottom - i * step * perKmh;
            canvas.drawRect(left, y, getWidth(), y + Math.max(1, density), grid);
            canvas.drawText(String.valueOf(i * step), left - 12 * density, y + 7 * density, text);
        }
        SimpleDateFormat clock = new SimpleDateFormat("HH:mm", Words.locale());
        float baseline = getHeight() - 4 * density;
        text.setTextAlign(Paint.Align.LEFT);
        canvas.drawText(clock.format(new Date(trip.start)), left, baseline, text);
        text.setTextAlign(Paint.Align.RIGHT);
        canvas.drawText(clock.format(new Date(trip.end())), getWidth(), baseline, text);
        drawSpeed(canvas, left, bottom, perKmh);
    }

    private void drawSpeed(Canvas canvas, float left, float bottom, float perKmh) {
        // Je Spalte ein Mittelwert, sonst wird aus einer langen Fahrt ein Strichcode.
        float column = 3 * density;
        int columns = Math.max(1, (int) ((getWidth() - left) / column));
        Path path = new Path();
        int point = 0;
        int speed = 0;
        for (int i = 0; i <= columns; i++) {
            float until = trip.duration() * (float) i / columns;
            int sum = 0;
            int count = 0;
            while (point < trip.size && trip.seconds[point] <= until) {
                speed = Math.min(trip.kmh[point], trip.maxKmh);
                sum += speed;
                count++;
                point++;
            }
            float y = bottom - (count == 0 ? speed : sum / (float) count) * perKmh;
            if (i == 0) {
                path.moveTo(left, y);
            } else {
                path.lineTo(left + (getWidth() - left) * i / columns, y);
            }
        }
        Path fill = new Path(path);
        fill.lineTo(getWidth(), bottom);
        fill.lineTo(left, bottom);
        fill.close();
        int color = accent & 0xFFFFFF;
        area.setShader(new LinearGradient(0, 0, 0, bottom, 0x73000000 | color, 0x0A000000 | color,
                Shader.TileMode.CLAMP));
        canvas.drawPath(fill, area);
        line.setColor(accent);
        canvas.drawPath(path, line);
    }
}
