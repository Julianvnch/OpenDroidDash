package app.opendroiddash.radio;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.View;

import app.opendroiddash.ui.Palette;

/** Logo eines Senders. android:tag="card" zeichnet es auf eine Karte mit Licht, "left" linksbündig. */
public final class LogoView extends View {
    private final RectF box = new RectF();
    private final Paint plate = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final boolean card;
    private final boolean left;
    private Station station;
    private int fallback;

    public LogoView(Context context, AttributeSet attributes) {
        super(context, attributes);
        card = "card".equals(getTag());
        left = "left".equals(getTag());
    }

    /** @param fallback Lichtfarbe ohne Logo */
    void show(Station station, int fallback) {
        if (station != null && station.equals(this.station) && fallback == this.fallback) {
            return;
        }
        this.station = station;
        this.fallback = fallback;
        setContentDescription(station == null ? null : station.label());
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        box.set(0, 0, getWidth(), getHeight());
        if (card) {
            StationCard.draw(getContext(), canvas, station, box, fallback);
        } else if (station != null) {
            if (Palette.isLight()) {
                // Viele Logos haben weiße Schrift und brauchen auf hellem Grund eine dunkle Fläche.
                plate.setColor(Palette.text());
                canvas.drawRoundRect(box, getHeight() * 0.16f, getHeight() * 0.16f, plate);
                box.inset(getWidth() * 0.08f, getHeight() * 0.12f);
            }
            LogoImages.draw(getContext(), canvas, station, box, left ? 0 : 0.5f, 255);
        }
    }
}
