package app.opendroiddash.radio;

import android.content.Context;
import android.graphics.Paint;
import android.util.AttributeSet;
import android.view.View;
import android.view.ViewConfiguration;

import java.util.ArrayList;
import java.util.List;

/** Gemeinsames aller Skalen: Sender, eingestellte Frequenz und Rückmeldung beim Drehen und Ziehen. */
abstract class DialView extends View {
    interface Listener {
        /** Frequenz unter dem Finger, noch nicht eingestellt. */
        void onPreview(int khz);

        void onTune(int khz);

        /** Langer Druck auf einen Sender. */
        void onEdit(Station station);
    }

    /** Ab hier abwärts gilt eine Bewegung als Wischen. */
    final int slop;
    final float dp;
    /** Auf den Skalen nach Frequenz sortiert, auf der Bühne in der Reihenfolge des Nutzers. */
    List<Station> stations = new ArrayList<>();
    /** Eingestellte Frequenz, 0 wenn unbekannt oder nicht UKW. */
    int khz;
    int accent;
    Listener listener;

    DialView(Context context, AttributeSet attributes) {
        super(context, attributes);
        dp = getResources().getDisplayMetrics().density;
        slop = ViewConfiguration.get(context).getScaledTouchSlop();
    }

    final void setUp(int accent, Listener listener) {
        this.accent = accent;
        this.listener = listener;
    }

    final void show(List<Station> stations, int khz) {
        if (!stations.equals(this.stations) || khz != this.khz) {
            List<Station> before = this.stations;
            this.stations = stations;
            this.khz = khz;
            onChanged(before);
            invalidate();
        }
    }

    /** @param before Sender vor der Änderung */
    void onChanged(List<Station> before) {
    }

    /** Verhindert, dass übergeordnete Ansichten das Ziehen übernehmen. */
    final void claimTouch() {
        getParent().requestDisallowInterceptTouchEvent(true);
    }

    final Paint stroke(float widthDp, int color) {
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeWidth(widthDp * dp);
        paint.setColor(color);
        return paint;
    }

    static float clamp(float value, float min, float max) {
        return Math.max(min, Math.min(max, value));
    }
}
