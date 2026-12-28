package app.opendroiddash.speed;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.util.AttributeSet;
import android.view.View;

import app.opendroiddash.R;
import app.opendroiddash.street.StreetInfo;
import app.opendroiddash.ui.Fonts;
import app.opendroiddash.ui.Palette;

/** Geschwindigkeit als große Zahl, daneben das Tempolimit. Zeichnet nur bei geändertem Wert neu. */
public final class SpeedView extends View {
    private static final float SIGN_RADIUS = 42;
    private static final float COMPACT_RADIUS = 31;
    private static final int RED = 0xFFFF2D46;

    private final Paint number = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint caption = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final LimitSign sign;
    private int kmh = -1;
    private int limit;
    private String message = "";
    private boolean compact;

    public SpeedView(Context context, AttributeSet attrs) {
        super(context, attrs);
        sign = new LimitSign(context);
        number.setTypeface(Fonts.light(context));
        number.setTextSize(176);
        number.setLetterSpacing(-0.035f);
        caption.setTypeface(Fonts.regular(context));
    }

    /** Einzeilig und rechtsbündig für andere Seiten; ohne GPS bleibt die Stelle leer. */
    public void setCompact() {
        compact = true;
        number.setTypeface(Fonts.regular(getContext()));
        number.setTextSize(54);
        number.setTextAlign(Paint.Align.RIGHT);
        caption.setTextSize(22);
    }

    public void showSpeed(int newKmh, int newLimit) {
        update(newKmh, "km/h", newLimit);
    }

    /** Kein gültiges Tempo: "--" statt eines alten Werts. */
    public void showMessage(String newMessage) {
        update(-1, newMessage, StreetInfo.UNKNOWN);
    }

    private void update(int newKmh, String newMessage, int newLimit) {
        if (kmh == newKmh && limit == newLimit && message.equals(newMessage)) {
            return;
        }
        kmh = newKmh;
        message = newMessage;
        limit = newLimit;
        setContentDescription(text() + " " + message
                + (limit == StreetInfo.UNKNOWN ? ""
                : ", " + (limit == StreetInfo.UNLIMITED ? getResources().getString(R.string.no_limit)
                        : getResources().getString(R.string.limit, limit)))
                + (SpeedLogic.isTooFast(kmh, limit) ? ", " + getResources().getString(R.string.too_fast) : ""));
        invalidate();
    }

    private String text() {
        return kmh < 0 ? "--" : String.valueOf(kmh);
    }

    /** Koordinaten in dp des Entwurfs. */
    @Override
    protected void onDraw(Canvas canvas) {
        float density = getResources().getDisplayMetrics().density;
        canvas.scale(density, density);
        boolean live = kmh >= 0;
        if (compact) {
            drawCompact(canvas, getWidth() / density);
            return;
        }
        number.setColor(!live ? Palette.secondary() : SpeedLogic.isTooFast(kmh, limit) ? RED : Palette.text());
        canvas.drawText(text(), 0, 131, number);
        caption.setColor(live ? Palette.secondary() : Palette.text());
        caption.setTextSize(live ? 26 : 30);
        canvas.drawText(message, 4, 173, caption);
        // Fester Platz bei ein- und zweistelligem Tempo, damit das Schild nicht wandert; 0 ist die breiteste Ziffer.
        float left = Math.max(number.measureText("00"), number.measureText(text()));
        sign.draw(canvas, limit, left + 28 + SIGN_RADIUS, 131 - 62, SIGN_RADIUS);
    }

    private void drawCompact(Canvas canvas, float right) {
        if (kmh < 0) {
            return;
        }
        // Der Platz des Schilds bleibt frei, wenn das Limit unbekannt ist, damit die Zahl nicht springt.
        float unit = right - 2 * COMPACT_RADIUS - 16 - caption.measureText(message);
        number.setColor(SpeedLogic.isTooFast(kmh, limit) ? RED : Palette.text());
        canvas.drawText(text(), unit - 8, 57, number);
        caption.setColor(Palette.secondary());
        canvas.drawText(message, unit, 57, caption);
        sign.draw(canvas, limit, right - COMPACT_RADIUS, 38, COMPACT_RADIUS);
    }
}
