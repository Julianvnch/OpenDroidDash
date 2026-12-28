package app.opendroiddash.sport;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.util.AttributeSet;
import android.view.View;

import app.opendroiddash.ui.Fonts;
import app.opendroiddash.util.Words;

/** Zifferblatt mit Sekundenzeiger, die Zeit steht groß in der Mitte. Maße in dp für 420 × 420. */
public final class DialView extends View {
    private static final float SIZE = 420;
    private static final float RADIUS = 204;

    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint face = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
    private final Paint numbers = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint time = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint note = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint hand = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path needle = new Path();
    private long millis;
    private String below = "";

    public DialView(Context context, AttributeSet attributes) {
        super(context, attributes);
        line.setStrokeCap(Paint.Cap.ROUND);
        face.setShader(new RadialGradient(0, 0, RADIUS, new int[]{0xFF14171C, 0xFF0B0C0F, 0xFF050506},
                new float[]{0, 0.75f, 1}, Shader.TileMode.CLAMP));
        numbers.setTypeface(Fonts.regular(context));
        numbers.setTextSize(26);
        numbers.setColor(0xFFC9CCD1);
        numbers.setTextAlign(Paint.Align.CENTER);
        time.setTypeface(Fonts.light(context));
        time.setTextSize(88);
        time.setColor(0xFFFFFFFF);
        time.setTextAlign(Paint.Align.CENTER);
        note.setTypeface(Fonts.regular(context));
        note.setTextSize(26);
        note.setColor(0xFFA6A9AE);
        note.setTextAlign(Paint.Align.CENTER);
        // Nur der äußere Teil des Zeigers, damit er nie über die Zeit läuft
        needle.moveTo(-3.500f, -128);
        needle.lineTo(3.500f, -128);
        needle.lineTo(1.200f, -196);
        needle.lineTo(-1.200f, -196);
        needle.close();
    }

    public void setAccent(int accent) {
        hand.setColor(accent);
    }

    /** @param below kleine Zeile unter der Zeit */
    public void show(long millis, String below) {
        if (millis != this.millis || !below.equals(this.below)) {
            this.millis = millis;
            this.below = below;
            invalidate();
        }
    }

    /** 9,4 – 1:23,4 */
    static String text(long millis) {
        long tenths = Math.max(0, millis) / 100;
        long minutes = tenths / 600;
        long seconds = tenths / 10 % 60;
        return (minutes == 0 ? String.valueOf(seconds) : minutes + (seconds < 10 ? ":0" : ":") + seconds)
                + Words.comma() + tenths % 10;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float scale = Math.min(getWidth(), getHeight()) / SIZE;
        canvas.translate(getWidth() / 2f, getHeight() / 2f);
        canvas.scale(scale, scale);
        canvas.drawCircle(0, 0, RADIUS, face);
        line.setStyle(Paint.Style.STROKE);
        line.setColor(0x4DFFFFFF);
        line.setStrokeWidth(1.5f);
        canvas.drawCircle(0, 0, RADIUS, line);
        for (int i = 0; i < 60; i++) {
            boolean large = i % 5 == 0;
            line.setColor(large ? 0xFFFFFFFF : 0xFF5D626B);
            line.setStrokeWidth(large ? 3 : 1.5f);
            canvas.drawLine(0, -196, 0, large ? -180 : -187, line);
            canvas.rotate(6);
        }
        for (int i = 0; i < 12; i++) {
            double angle = Math.toRadians(i * 30);
            canvas.drawText(String.valueOf(i == 0 ? 60 : i * 5), (float) (156 * Math.sin(angle)),
                    (float) (-156 * Math.cos(angle)) + 9, numbers);
        }
        String text = text(millis);
        time.setTextSize(text.length() > 5 ? 72 : 88);
        canvas.drawText(text, 0, 24, time);
        canvas.drawText(below, 0, 66, note);
        canvas.rotate(millis % 60000 * 0.006f);
        canvas.drawPath(needle, hand);
    }
}
