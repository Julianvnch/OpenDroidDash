package app.opendroiddash.car;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.os.SystemClock;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;
import android.widget.ImageView;

import app.opendroiddash.Personal;
import app.opendroiddash.R;
import app.opendroiddash.ui.Fonts;
import app.opendroiddash.ui.Palette;

/**
 * Begrüßung auf der Startseite: Im Dunkeln gehen die Scheinwerfer an, dann kommt das Auto dazu, dann die Bedienung.
 * Das Auto steht dabei schon an seinem Platz. Dauert anderthalb Sekunden, ein Tipp beendet sie sofort.
 */
public final class GreetingView extends View {
    private static final long LENGTH_MS = 1500;
    /** Das Bild des Autos ist 1392 Punkte breit und 928 dp. */
    private static final float PIXELS_PER_DP = 1.5f;
    /** Ist das Auto bis dahin nicht gezeichnet, etwa bei langsamem Start, entfällt die Begrüßung. */
    private static final long PATIENCE_MS = 1500;

    private final Paint light = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Shader glow = new RadialGradient(0, 0, 1, new int[]{0xFFFFFFFF, 0x59E6F0FF, 0x00E6F0FF},
            new float[]{0, 0.35f, 1}, Shader.TileMode.CLAMP);
    private final Matrix matrix = new Matrix();
    private final Runnable frame = this::advance;

    /** Lage der Scheinwerfer in dp des Entwurfs. */
    private float[] lamps = {};
    private String words = "";

    private ImageView car;
    private View[] lit = new View[0];
    private View[] controls = new View[0];
    private Runnable after;
    private boolean running;
    private boolean swallowing;
    private long waitingSince;
    /** Beginn der Bewegung, 0 solange noch gewartet wird. */
    private long begin;
    private float time;

    public GreetingView(Context context, AttributeSet attributes) {
        super(context, attributes);
        text.setColor(Palette.text());
        text.setTypeface(Fonts.light(context));
        text.setTextSize(54);
    }

    /**
     * @param lit      kommt mit dem Auto aus dem Dunkeln
     * @param controls erscheint erst am Ende
     */
    public void setUp(ImageView car, View[] lit, View[] controls) {
        this.car = car;
        this.lit = lit;
        this.controls = controls;
    }

    /** @param after läuft, sobald die fertige Startseite zu sehen ist */
    public void start(Runnable after) {
        this.after = after;
        double[] pixels = Personal.numbers(getResources().getString(MyCar.load(getContext()).shape.lights));
        lamps = new float[pixels.length];
        for (int i = 0; i < lamps.length; i++) {
            lamps[i] = (float) pixels[i] / PIXELS_PER_DP;
        }
        words = Personal.text(getContext(), R.string.personal_greeting, R.string.greeting);
        running = true;
        begin = 0;
        waitingSince = SystemClock.uptimeMillis();
        show(0);
        setVisibility(VISIBLE);
        postOnAnimation(frame);
    }

    /** Zeigt sofort die fertige Startseite. */
    public void end() {
        if (running) {
            running = false;
            removeCallbacks(frame);
            show(LENGTH_MS);
            setVisibility(GONE);
            after.run();
        }
    }

    /** Ein Tipp beendet nur die Begrüßung: Die Tasten darunter sind noch nicht zu sehen. */
    public boolean skip(MotionEvent event) {
        if (event.getActionMasked() == MotionEvent.ACTION_DOWN) {
            swallowing = running;
            end();
        }
        return swallowing;
    }

    private void advance() {
        long now = SystemClock.uptimeMillis();
        if (begin == 0 && hasWindowFocus() && car.getDrawable() != null) {
            begin = now;
        }
        if (begin == 0 ? now - waitingSince > PATIENCE_MS : now - begin >= LENGTH_MS) {
            end();
            return;
        }
        show(begin == 0 ? 0 : now - begin);
        postOnAnimation(frame);
    }

    private void show(float time) {
        this.time = time;
        float body = ramp(200, 800);
        car.setAlpha(body);
        for (View view : lit) {
            view.setAlpha(body);
        }
        float rest = ramp(1150, LENGTH_MS);
        for (View view : controls) {
            view.setAlpha(rest);
        }
        invalidate();
    }

    /** Weich von 0 auf 1 zwischen zwei Zeitpunkten. */
    private float ramp(float from, float to) {
        float part = Math.max(0, Math.min(1, (time - from) / (to - from)));
        return part * part * (3 - 2 * part);
    }

    /** Maße in dp des Entwurfs, die Scheinwerfer liegen dort, wo sie im Bild des Autos sind. */
    @Override
    protected void onDraw(Canvas canvas) {
        float density = getResources().getDisplayMetrics().density;
        canvas.scale(density, density);
        float strength = ramp(0, 220) * (1 - ramp(900, 1350));
        float left = getWidth() / density - 928;
        if (lamps.length == 4) {
            glow(canvas, left + lamps[0], lamps[1], 120, 70, strength * 0.7f);
            glow(canvas, left + lamps[0], lamps[1], 46, 11, strength);
            glow(canvas, left + lamps[2], lamps[3], 60, 52, strength * 0.6f);
            glow(canvas, left + lamps[2], lamps[3], 14, 14, strength);
        }
        text.setAlpha(Math.round(255 * ramp(150, 450) * (1 - ramp(950, 1200))));
        canvas.drawText(words, 42, 180, text);
    }

    private void glow(Canvas canvas, float x, float y, float radiusX, float radiusY, float strength) {
        matrix.setScale(radiusX, radiusY);
        matrix.postTranslate(x, y);
        glow.setLocalMatrix(matrix);
        light.setShader(glow);
        light.setAlpha(Math.round(255 * strength));
        canvas.drawRect(x - radiusX, y - radiusY, x + radiusX, y + radiusY, light);
    }
}
