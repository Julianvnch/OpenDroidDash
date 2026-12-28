package app.opendroiddash.car;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;

import app.opendroiddash.R;

/** Zeigt das Kennzeichen, beim Bearbeiten mit einem Strich unter dem gewählten Teil. */
public final class PlateView extends View {
    interface Listener {
        void onPart(int part);
    }

    private final PlatePainter painter;
    private final Paint mark = new Paint(Paint.ANTI_ALIAS_FLAG);
    private Plate plate = Plate.NONE;
    private int marked = -1;
    private Listener listener;

    public PlateView(Context context, AttributeSet attributes) {
        super(context, attributes);
        painter = new PlatePainter(context);
    }

    void show(Plate plate) {
        this.plate = plate;
        setContentDescription(plate.isEmpty() ? getResources().getString(R.string.app_name) : plate.toString());
        invalidate();
    }

    void edit(int accent, Listener listener) {
        mark.setColor(accent);
        this.listener = listener;
    }

    void mark(int part) {
        marked = part;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float scale = getWidth() / (float) PlatePainter.WIDTH;
        canvas.scale(scale, scale);
        painter.draw(canvas, plate, listener != null);
        if (marked >= 0) {
            // Ein leerer Teil bekommt trotzdem einen sichtbaren Strich.
            float middle = (painter.edges[marked * 2] + painter.edges[marked * 2 + 1]) / 2;
            float half = Math.max(24, (painter.edges[marked * 2 + 1] - painter.edges[marked * 2]) / 2);
            canvas.drawRoundRect(middle - half, 176, middle + half, 186, 5, 5, mark);
        }
    }

    @Override
    @SuppressLint("ClickableViewAccessibility") // Die Leertaste wechselt den Teil ebenfalls.
    public boolean onTouchEvent(MotionEvent event) {
        if (listener == null) {
            return super.onTouchEvent(event);
        }
        if (event.getActionMasked() == MotionEvent.ACTION_UP) {
            float x = event.getX() * PlatePainter.WIDTH / getWidth();
            listener.onPart(x < (painter.edges[1] + painter.edges[2]) / 2 ? Plate.CITY
                    : x < (painter.edges[3] + painter.edges[4]) / 2 ? Plate.LETTERS : Plate.NUMBER);
        }
        return true;
    }
}
