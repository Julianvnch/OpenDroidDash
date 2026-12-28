package app.opendroiddash.street;

import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.util.AttributeSet;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import app.opendroiddash.R;

/** Straße mit Ort und Nummer. Wechsel blenden weich über, damit am Rand des Blickfelds nichts springt. */
public final class StreetView extends LinearLayout {
    private static final long FADE_MS = 180;
    /** Schriftgrößen für den Namen, die größte passende gewinnt. */
    private static final int[] NAME_SIZES = {32, 29, 26, 23};

    private StreetInfo shown = StreetInfo.NONE;

    public StreetView(Context context, AttributeSet attrs) {
        super(context, attrs);
        setAlpha(0);
    }

    public void show(StreetInfo info) {
        if (info.street.equals(shown.street) && info.number.equals(shown.number)
                && info.place.equals(shown.place)) {
            return;
        }
        boolean wasEmpty = shown.street.isEmpty();
        shown = info;
        animate().cancel();
        if (info.street.isEmpty()) {
            animate().alpha(0).setDuration(FADE_MS);
        } else if (wasEmpty) {
            fill();
            animate().alpha(1).setDuration(FADE_MS);
        } else {
            animate().alpha(0).setDuration(FADE_MS).withEndAction(() -> {
                fill();
                animate().alpha(1).setDuration(FADE_MS);
            });
        }
    }

    private void fill() {
        // Ohne eigenen Namen ist die Nummer die Hauptsache und steht groß als Schild da.
        boolean numberOnly = !shown.number.isEmpty() && shown.street.startsWith(shown.number);
        TextView street = findViewById(R.id.street);
        street.setText(shown.street);
        fit(street);
        street.setVisibility(numberOnly ? GONE : VISIBLE);
        plate(R.id.street_plate, numberOnly);
        plate(R.id.street_number, !numberOnly && !shown.number.isEmpty());
        // Neben dem Schild ist nur Platz für die Stadt, nicht für den Bezirk.
        ((TextView) findViewById(R.id.street_place)).setText(
                shown.number.isEmpty() ? shown.place : shown.place.split(" · ")[0]);
    }

    /** Größte Schrift, bei der der Name in zwei Zeilen passt. Umbrochen wird nur an Leerzeichen und Bindestrich. */
    private void fit(TextView view) {
        int width = getLayoutParams().width;
        String[] parts = shown.street.split("(?<=[ -])");
        for (int size : NAME_SIZES) {
            view.setTextSize(size);
            int lines = 1;
            float used = 0;
            boolean fits = true;
            for (String part : parts) {
                float needed = view.getPaint().measureText(part.trim());
                if (used + needed > width) {
                    lines++;
                    used = 0;
                }
                fits &= needed <= width;
                used += view.getPaint().measureText(part);
            }
            if (fits && lines <= 2) {
                return;
            }
        }
    }

    /** Autobahn weiß auf Blau, Bundesstraße schwarz auf Gelb. */
    private void plate(int id, boolean visible) {
        TextView plate = findViewById(id);
        plate.setVisibility(visible ? View.VISIBLE : View.GONE);
        if (visible) {
            boolean motorway = shown.number.startsWith("A");
            float density = getResources().getDisplayMetrics().density;
            GradientDrawable sign = new GradientDrawable();
            sign.setColor(motorway ? 0xFF1455B4 : 0xFFF6C915);
            sign.setCornerRadius(6 * density);
            sign.setStroke(Math.round(1.5f * density), motorway ? 0xFFFFFFFF : 0xFF15171B);
            plate.setBackground(sign);
            plate.setTextColor(motorway ? 0xFFFFFFFF : 0xFF15171B);
            plate.setText(shown.number);
        }
    }
}
