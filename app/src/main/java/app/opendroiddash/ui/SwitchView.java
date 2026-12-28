package app.opendroiddash.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.util.AttributeSet;
import android.view.View;

/** Schiebeschalter zum Ansehen, getippt wird auf die ganze Zeile. */
public final class SwitchView extends View {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private int accent;
    private boolean on;

    public SwitchView(Context context, AttributeSet attributes) {
        super(context, attributes);
    }

    public void show(boolean on, int accent) {
        this.on = on;
        this.accent = accent;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float radius = getHeight() / 2f;
        paint.setColor(on ? accent : 0xFF353A43);
        canvas.drawRoundRect(0, 0, getWidth(), getHeight(), radius, radius, paint);
        paint.setColor(on ? 0xFFFFFFFF : 0xFFB4B9C2);
        canvas.drawCircle(on ? getWidth() - radius : radius, radius, radius * 0.8f, paint);
    }
}
