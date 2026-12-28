package app.opendroiddash.car;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;

import app.opendroiddash.R;
import app.opendroiddash.ui.Fonts;

/** Zeichnet ein Kennzeichen auf eine Fläche von 802 × 200. */
final class PlatePainter {
    static final int WIDTH = 802;
    static final int HEIGHT = 200;
    private static final float LEFT = 104;
    private static final float RIGHT = 780;
    private static final float BASELINE = 168;
    private static final float LETTER_HEIGHT = 136;
    private static final float SEAL = 82;
    private static final float GAP = 22;
    private static final float MAX_STRETCH = 0.92f;
    private static final List<String> EUROPEAN_UNION = Arrays.asList("A", "B", "BG", "CY", "CZ", "D", "DK", "E", "EST", "F", "FIN",
            "GR", "H", "HR", "I", "IRL", "L", "LT", "LV", "M", "NL", "P", "PL", "RO", "S", "SK", "SLO");

    private final Context context;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
    /** Land im blauen Feld, leer ohne Feld. */
    private final String country;
    /** Lücke nach dem ersten Teil, in Deutschland mit Platz für die Plaketten. */
    private final float seal;
    /** Linke und rechte Kante der drei Teile nach dem letzten Zeichnen. */
    final float[] edges = new float[Plate.PARTS * 2];

    PlatePainter(Context context) {
        this.context = context;
        country = context.getString(R.string.personal_plate_country);
        seal = country.equals("D") ? SEAL + GAP : 0;
        text.setTypeface(Fonts.medium(context));
        text.setColor(0xFF0B0B0C);
        text.setTextSize(200);
        Rect bounds = new Rect();
        text.getTextBounds("H", 0, 1, bounds);
        text.setTextSize(200 * LETTER_HEIGHT / bounds.height());
        text.setStyle(Paint.Style.FILL_AND_STROKE);
        text.setStrokeWidth(5);
    }

    /** @param editing true zeigt auch ein leeres Kennzeichen als Schild zum Ausfüllen */
    void draw(Canvas canvas, Plate plate, boolean editing) {
        layout(plate);
        RectF all = new RectF(0, 0, WIDTH, HEIGHT);
        if (plate.isEmpty() && !editing) {
            drawName(canvas, all);
            return;
        }
        fill(canvas, all, 16, 0xFF0B0B0C);
        all.inset(8, 8);
        fill(canvas, all, 10, 0xFFFBFBFB);
        if (!country.isEmpty()) {
            canvas.save();
            canvas.clipRect(0, 0, 90, HEIGHT);
            fill(canvas, all, 10, 0xFF2A62C4);
            canvas.restore();
            drawCountry(canvas);
        }
        float middle = (edges[1] + edges[2]) / 2;
        if (country.equals("D")) {
            circle(canvas, middle, 52, 31, 0xFF8A7A1E);
            circle(canvas, middle, 52, 28, 0xFFDFC445);
            circle(canvas, middle, 136, 40, 0xFF8B8E94);
            circle(canvas, middle, 136, 37, 0xFFD5D7DA);
            circle(canvas, middle, 136, 22, 0xFFA9ACB2);
        }
        for (int i = 0; i < Plate.PARTS; i++) {
            canvas.drawText(plate.part(i), edges[i * 2], BASELINE, text);
        }
    }

    /** Dunkles Schild mit dem Namen der App, gesperrt gesetzt. */
    private void drawName(Canvas canvas, RectF all) {
        fill(canvas, all, 16, 0xFF2A2D33);
        all.inset(6, 6);
        fill(canvas, all, 12, 0xFF0E1013);
        String name = context.getString(R.string.app_name).toUpperCase(Locale.ROOT);
        paint.setTypeface(Fonts.medium(context));
        paint.setTextAlign(Paint.Align.CENTER);
        paint.setLetterSpacing(0.14f);
        paint.setTextSize(118);
        paint.setTextSize(118 * Math.min(1, (WIDTH - 110) / paint.measureText(name)));
        paint.setColor(0xFFE9EBEE);
        canvas.drawText(name, WIDTH / 2f + paint.getTextSize() * 0.07f, HEIGHT / 2f + paint.getTextSize() * 0.36f, paint);
        paint.setLetterSpacing(0);
    }

    /** Lange Kennzeichen werden schmaler gesetzt, wie bei der Engschrift. */
    private void layout(Plate plate) {
        text.setTextScaleX(1);
        float letters = 0;
        for (int i = 0; i < Plate.PARTS; i++) {
            letters += text.measureText(plate.part(i));
        }
        float left = country.isEmpty() ? WIDTH - RIGHT : LEFT;
        float fixed = seal + GAP * 2;
        text.setTextScaleX(letters == 0 ? 1 : Math.min(MAX_STRETCH, (RIGHT - left - fixed) / letters));
        float width = fixed;
        for (int i = 0; i < Plate.PARTS; i++) {
            width += text.measureText(plate.part(i));
        }
        float x = left + (RIGHT - left - width) / 2;
        for (int i = 0; i < Plate.PARTS; i++) {
            edges[i * 2] = x;
            x += text.measureText(plate.part(i));
            edges[i * 2 + 1] = x;
            x += i == Plate.CITY ? seal + GAP : GAP;
        }
    }

    /** Kürzel, in der EU mit den Sternen darüber. */
    private void drawCountry(Canvas canvas) {
        boolean stars = EUROPEAN_UNION.contains(country);
        for (int i = 0; i < 12 && stars; i++) {
            double angle = Math.PI * 2 * i / 12;
            circle(canvas, 49 + (float) Math.cos(angle) * 27, 66 + (float) Math.sin(angle) * 27, 3.4f, 0xFFFFDD33);
        }
        paint.setColor(0xFFFFFFFF);
        paint.setTypeface(Fonts.medium(context));
        paint.setTextSize(country.length() > 2 ? 34 : country.length() > 1 ? 44 : 56);
        paint.setTextAlign(Paint.Align.CENTER);
        canvas.drawText(country, 49, stars ? 164 : 118, paint);
    }

    private void fill(Canvas canvas, RectF box, float radius, int color) {
        paint.setColor(color);
        canvas.drawRoundRect(box, radius, radius, paint);
    }

    private void circle(Canvas canvas, float x, float y, float radius, int color) {
        paint.setColor(color);
        canvas.drawCircle(x, y, radius, paint);
    }
}
