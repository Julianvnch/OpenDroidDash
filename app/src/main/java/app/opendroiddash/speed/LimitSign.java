package app.opendroiddash.speed;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;

import app.opendroiddash.street.StreetInfo;
import app.opendroiddash.ui.Fonts;

/** Zeichnet das Tempolimit als Verkehrsschild, bei freier Fahrt das Schild „Ende aller Verbote“. */
final class LimitSign {
    private static final int RED = 0xFFC8102E;
    private static final int BLACK = 0xFF15171B;
    private static final int WHITE = 0xFFF7F8FA;

    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint digits = new Paint(Paint.ANTI_ALIAS_FLAG);

    LimitSign(Context context) {
        line.setStyle(Paint.Style.STROKE);
        digits.setTypeface(Fonts.medium(context));
        digits.setTextAlign(Paint.Align.CENTER);
        digits.setColor(BLACK);
    }

    void draw(Canvas canvas, int limit, float x, float y, float radius) {
        if (limit == StreetInfo.UNKNOWN) {
            return;
        }
        fill.setColor(WHITE);
        canvas.drawCircle(x, y, radius, fill);
        if (limit == StreetInfo.UNLIMITED) {
            drawEnd(canvas, x, y, radius);
            return;
        }
        line.setColor(RED);
        line.setStrokeWidth(radius * 0.2f);
        canvas.drawCircle(x, y, radius * 0.86f, line);
        String text = String.valueOf(limit);
        digits.setTextSize(radius * (text.length() > 2 ? 0.86f : 1.12f));
        // Barlow: Ziffern sind 0,7 der Schriftgröße hoch.
        canvas.drawText(text, x, y + digits.getTextSize() * 0.35f, digits);
    }

    /** Fünf schräge Striche von unten links nach oben rechts. */
    private void drawEnd(Canvas canvas, float x, float y, float radius) {
        line.setColor(BLACK);
        line.setStrokeWidth(radius * 0.06f);
        canvas.drawCircle(x, y, radius * 0.93f, line);
        line.setStrokeWidth(radius * 0.075f);
        canvas.save();
        canvas.rotate(-45, x, y);
        for (int i = -2; i <= 2; i++) {
            float offset = i * radius * 0.17f;
            float half = (float) Math.sqrt(0.81 * radius * radius - offset * offset);
            canvas.drawLine(x - half, y + offset, x + half, y + offset, line);
        }
        canvas.restore();
    }
}
