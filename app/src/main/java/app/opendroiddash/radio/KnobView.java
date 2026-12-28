package app.opendroiddash.radio;

import android.annotation.SuppressLint;
import android.content.Context;
import android.content.res.TypedArray;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.graphics.SweepGradient;
import android.graphics.drawable.Drawable;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;

/** Drehknopf aus Metall mit Symbol (android:src). Tippen drückt ihn, Drehen meldet Rasten. */
public final class KnobView extends View {
    interface OnTurn {
        /** @param clicks Rasten seit der letzten Meldung, positiv im Uhrzeigersinn */
        void onTurn(int clicks);
    }

    private static final int GROOVES = 72;
    private static final float DEGREES_PER_CLICK = 10;

    private final Paint shadow = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
    private final Paint metal = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
    private final Paint cap = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
    private final Paint rim = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint groove = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint edge = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Drawable icon;
    private final int slop;
    private OnTurn onTurn;
    private float turned;
    private float lastAngle;
    private float rest;
    private float downX;
    private float downY;
    private boolean turning;

    public KnobView(Context context, AttributeSet attributes) {
        super(context, attributes);
        TypedArray values = context.obtainStyledAttributes(attributes, new int[]{android.R.attr.src});
        icon = values.getDrawable(0);
        values.recycle();
        slop = ViewConfiguration.get(context).getScaledTouchSlop();
        rim.setColor(0xFF15171B);
        groove.setColor(0xFF41454E);
        edge.setStyle(Paint.Style.STROKE);
        edge.setColor(0x38FFFFFF);
    }

    void setOnTurn(OnTurn onTurn) {
        this.onTurn = onTurn;
    }

    @Override
    protected void onSizeChanged(int width, int height, int oldWidth, int oldHeight) {
        float x = width / 2f;
        float y = height / 2f;
        float radius = width / 2f;
        shadow.setShader(new RadialGradient(x, y + radius * 0.06f, radius, new int[]{0xFF000000, 0xE6000000, 0},
                new float[]{0, 0.8f, 1}, Shader.TileMode.CLAMP));
        metal.setShader(new SweepGradient(x, y, new int[]{0xFF6B7079, 0xFF24272D, 0xFF4C5058, 0xFF1C1F24, 0xFF6B7079,
                0xFF24272D, 0xFF4C5058, 0xFF1C1F24, 0xFF6B7079}, null));
        cap.setShader(new LinearGradient(0, y - radius * 0.55f, 0, y + radius * 0.55f, 0xFF30343B, 0xFF14161A,
                Shader.TileMode.CLAMP));
        groove.setStrokeWidth(radius * 0.026f);
        edge.setStrokeWidth(radius * 0.014f);
        int size = Math.round(radius * 0.28f);
        if (icon != null) {
            icon.setBounds(width / 2 - size, height / 2 - size, width / 2 + size, height / 2 + size);
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float x = getWidth() / 2f;
        float y = getHeight() / 2f;
        float radius = getWidth() / 2f;
        canvas.drawCircle(x, y, radius, shadow);
        canvas.drawCircle(x, y, radius * 0.87f, rim);
        canvas.save();
        canvas.rotate(turned, x, y);
        for (int i = 0; i < GROOVES; i++) {
            canvas.drawLine(x, y - radius * 0.865f, x, y - radius * 0.72f, groove);
            canvas.rotate(360f / GROOVES, x, y);
        }
        canvas.restore();
        canvas.drawCircle(x, y, radius * 0.87f, edge);
        canvas.drawCircle(x, y, radius * 0.72f, metal);
        canvas.drawCircle(x, y, radius * 0.72f, edge);
        canvas.drawCircle(x, y, radius * 0.56f, cap);
        canvas.drawCircle(x, y, radius * 0.56f, edge);
        if (icon != null) {
            icon.setAlpha(isPressed() ? 150 : 255);
            icon.draw(canvas);
        }
    }

    @Override
    protected void drawableStateChanged() {
        super.drawableStateChanged();
        invalidate();
    }

    @Override
    @SuppressLint("ClickableViewAccessibility") // Tippen läuft über performClick von View.
    public boolean onTouchEvent(MotionEvent event) {
        if (onTurn == null) {
            return super.onTouchEvent(event);
        }
        float angle = (float) Math.toDegrees(Math.atan2(event.getY() - getHeight() / 2f, event.getX() - getWidth() / 2f));
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downX = event.getX();
                downY = event.getY();
                lastAngle = angle;
                rest = 0;
                turning = false;
                getParent().requestDisallowInterceptTouchEvent(true);
                break;
            case MotionEvent.ACTION_MOVE:
                if (!turning && Math.hypot(event.getX() - downX, event.getY() - downY) > slop) {
                    turning = true;
                    lastAngle = angle;
                    MotionEvent cancel = MotionEvent.obtain(event);
                    cancel.setAction(MotionEvent.ACTION_CANCEL);
                    super.onTouchEvent(cancel); // Beim Drehen soll weder Tippen noch langes Drücken auslösen.
                    cancel.recycle();
                }
                if (turning) {
                    turn(angle);
                    return true;
                }
                break;
            default:
                if (turning) {
                    return true;
                }
        }
        return super.onTouchEvent(event);
    }

    private void turn(float angle) {
        float change = angle - lastAngle;
        change = change > 180 ? change - 360 : change < -180 ? change + 360 : change;
        lastAngle = angle;
        turned += change;
        rest += change;
        int clicks = (int) (rest / DEGREES_PER_CLICK);
        if (clicks != 0) {
            rest -= clicks * DEGREES_PER_CLICK;
            onTurn.onTurn(clicks);
        }
        invalidate();
    }
}
