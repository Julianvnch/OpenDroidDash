package app.opendroiddash.ui;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.view.View;

/**
 * Schaltfläche: dunkles Glas mit feiner Kante, die nach unten verblasst. Farbe gibt es nur, wenn
 * sie ausgewählt ist: Rand und auslaufendes Licht in der Akzentfarbe.
 */
public final class TileDrawable extends Drawable {
    private static final float RADIUS_DP = 8;

    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
    private final Paint border = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint light = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
    private final Paint activeBorder = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pressedFill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint neutralFill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint solidFill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF box = new RectF();
    private final float density;
    private final int accent;
    private boolean active;
    private boolean frameOnly;
    private boolean neutral;
    private boolean lifted;
    private boolean pressed;

    TileDrawable(float density, int accent) {
        this.density = density;
        this.accent = accent & 0xFFFFFF;
        border.setStyle(Paint.Style.STROKE);
        border.setStrokeWidth(Math.max(1, density));
        activeBorder.setStyle(Paint.Style.STROKE);
        activeBorder.setStrokeWidth(2 * density);
        activeBorder.setColor(accent);
        pressedFill.setColor(Palette.text(0x24));
        neutralFill.setColor(Palette.text(0x1F));
        solidFill.setColor(Palette.tileLifted());
    }

    public static void setActive(View tile, boolean active) {
        TileDrawable drawable = (TileDrawable) tile.getBackground();
        drawable.active = active;
        drawable.invalidateSelf();
    }

    /** Wie {@link #setActive}, aber mit heller statt farbiger Füllung, damit bunte Logos darauf lesbar bleiben. */
    public static void setSelected(View tile, boolean selected) {
        ((TileDrawable) tile.getBackground()).neutral = true;
        setActive(tile, selected);
    }

    /** Undurchsichtig, solange die Kachel über andere gezogen wird. */
    public static void setLifted(View tile, boolean lifted) {
        TileDrawable drawable = (TileDrawable) tile.getBackground();
        drawable.lifted = lifted;
        drawable.invalidateSelf();
    }

    /** Nur der Rand, damit ein Bild darunter sichtbar bleibt. */
    public static void setActiveFrame(View tile, boolean active) {
        ((TileDrawable) tile.getBackground()).frameOnly = true;
        setActive(tile, active);
    }

    @Override
    protected void onBoundsChange(Rect b) {
        fill.setShader(vertical(b, Palette.tileTop(), Palette.tileBottom()));
        border.setShader(vertical(b, Palette.text(0x3D), Palette.text(0x12)));
        light.setShader(vertical(b, 0x1A000000 | accent, 0x59000000 | accent));
    }

    private static Shader vertical(Rect b, int top, int bottom) {
        return new LinearGradient(0, b.top, 0, b.bottom, top, bottom, Shader.TileMode.CLAMP);
    }

    @Override
    public void draw(Canvas canvas) {
        float radius = RADIUS_DP * density;
        box.set(getBounds());
        if (lifted) {
            canvas.drawRoundRect(box, radius, radius, solidFill);
        }
        if (!frameOnly) {
            canvas.drawRoundRect(box, radius, radius, fill);
            if (active) {
                canvas.drawRoundRect(box, radius, radius, neutral ? neutralFill : light);
            }
        }
        if (pressed) {
            canvas.drawRoundRect(box, radius, radius, pressedFill);
        }
        Paint line = active ? activeBorder : border;
        float inset = line.getStrokeWidth() / 2;
        box.inset(inset, inset);
        canvas.drawRoundRect(box, radius - inset, radius - inset, line);
    }

    @Override
    public boolean isStateful() {
        return true;
    }

    @Override
    protected boolean onStateChange(int[] state) {
        boolean now = false;
        for (int attribute : state) {
            now |= attribute == android.R.attr.state_pressed || attribute == android.R.attr.state_focused;
        }
        if (now == pressed) {
            return false;
        }
        pressed = now;
        invalidateSelf();
        return true;
    }

    @Override
    public void setAlpha(int alpha) {
        // Durchscheinende Kacheln regelt View.setAlpha.
    }

    @Override
    public void setColorFilter(ColorFilter filter) {
        // Nicht gebraucht.
    }

    @Override
    @SuppressWarnings("deprecation") // Seit API 29 ohne Wirkung, davor Pflicht.
    public int getOpacity() {
        return PixelFormat.TRANSLUCENT;
    }
}
