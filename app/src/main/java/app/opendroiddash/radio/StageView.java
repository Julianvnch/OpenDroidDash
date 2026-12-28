package app.opendroiddash.radio;

import android.animation.ValueAnimator;
import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LightingColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.RectF;
import android.graphics.Shader;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.ViewConfiguration;
import android.view.animation.DecelerateInterpolator;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import app.opendroiddash.ui.Palette;

/** Senderkarten wie auf einer Drehbühne: die laufende vorn, die Nachbarn schräg dahinter. Der Kreis hat kein Ende. */
public final class StageView extends DialView {
    private static final float CARD_WIDTH = 356;
    private static final float CARD_HEIGHT = 236;
    private static final float REFLECTION = 72;
    private static final float GAP = 5;
    /** Rand um das Kartenbild, damit schräge Kanten glatt bleiben. */
    private static final float EDGE = 2;
    private static final float FIRST_STEP = 278;
    private static final float NEXT_STEP = 138;
    private static final long MOVE_MS = 380;
    private static final float FLING_SECONDS = 0.15f;
    private static final int VISIBLE_EACH_SIDE = 2;

    private final Map<Station, Bitmap> cards = new HashMap<>();
    private final Paint picture = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.ANTI_ALIAS_FLAG);
    private final Matrix matrix = new Matrix();
    private final float[] from = new float[8];
    private final float[] to = new float[8];
    private final Runnable longPress = this::longPress;
    /** Karte in der Mitte, während der Bewegung auch dazwischen. Zählt über das Ende der Senderliste hinaus weiter. */
    private float position;
    /** Wohin sich die Bühne dreht oder wo sie steht. */
    private int goal;
    private boolean placed;
    private boolean dragging;
    private boolean pressedLong;
    private float downX;
    private float lastX;
    private VelocityTracker velocity;
    private ValueAnimator move;

    public StageView(Context context, AttributeSet attributes) {
        super(context, attributes);
    }

    @Override
    void onChanged(List<Station> before) {
        cards.keySet().retainAll(stations);
        if (dragging || khz == 0) {
            return;
        }
        int target = indexOf(stations, khz);
        if (!before.equals(stations)) {
            // Kam eine Karte dazu oder fiel eine weg, bleibt die bisher mittlere in der Mitte.
            int kept = before.isEmpty() ? -1
                    : indexOf(stations, before.get(wrap(Math.round(position), before.size())).khz);
            stop();
            goal = Math.max(0, kept >= 0 ? kept : target);
            position = goal;
        }
        if (target >= 0) {
            // Der kürzere Weg im Kreis.
            int steps = wrap(target - goal, stations.size());
            turnTo(goal + (steps > stations.size() / 2 ? steps - stations.size() : steps));
        }
    }

    private static int wrap(int index, int count) {
        return (index % count + count) % count;
    }

    private Station station(int index) {
        return stations.get(wrap(index, stations.size()));
    }

    private static int indexOf(List<Station> list, int khz) {
        for (int i = 0; i < list.size(); i++) {
            if (list.get(i).khz == khz) {
                return i;
            }
        }
        return -1;
    }

    private void stop() {
        if (move != null) {
            move.cancel();
            move = null;
        }
    }

    private void turnTo(int target) {
        if (placed && target == goal && (position == goal || move != null)) {
            return; // Dreht sich schon dorthin.
        }
        stop();
        goal = target;
        if (!placed) {
            placed = true;
            position = target;
            return;
        }
        move = ValueAnimator.ofFloat(position, target).setDuration(MOVE_MS);
        move.setInterpolator(new DecelerateInterpolator(2));
        move.addUpdateListener(animation -> {
            position = (float) animation.getAnimatedValue();
            invalidate();
        });
        move.start();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        int middle = Math.round(position);
        for (int distance = VISIBLE_EACH_SIDE + 1; distance > 0; distance--) {
            draw(canvas, middle - distance);
            draw(canvas, middle + distance);
        }
        draw(canvas, middle);
    }

    private void draw(Canvas canvas, int index) {
        if (stations.isEmpty() || stations.size() == 1 && index != Math.round(position)) {
            return;
        }
        float offset = index - position;
        float near = Math.min(1, Math.abs(offset));
        float far = clamp(Math.abs(offset) - 1, 0, 2);
        float scale = 1 - 0.2f * near - 0.13f * far;
        float width = CARD_WIDTH * scale * (1 - 0.13f * near - 0.08f * far) * dp;
        float height = CARD_HEIGHT * scale * dp;
        float x = getWidth() / 2f + Math.signum(offset) * (FIRST_STEP * near + NEXT_STEP * far) * dp;
        float middle = CARD_HEIGHT / 2 * dp;
        // Die Kante zur Mitte hin liegt weiter hinten und ist deshalb kürzer.
        float back = 1 - 0.12f * near;
        float leftScale = offset > 0 ? back : 1;
        float rightScale = offset < 0 ? back : 1;
        float below = (CARD_HEIGHT / 2 + GAP + REFLECTION) / (CARD_HEIGHT / 2);

        Bitmap card = card(station(index));
        float edge = EDGE * dp;
        quad(from, edge, card.getWidth() - edge, edge, edge, card.getHeight(), card.getHeight());
        quad(to, x - width / 2, x + width / 2, middle - height / 2 * leftScale, middle - height / 2 * rightScale,
                middle + height / 2 * leftScale * below, middle + height / 2 * rightScale * below);
        matrix.setPolyToPoly(from, 0, to, 0, 4);
        // Dunkler statt durchsichtig, sonst scheinen die Logos dahinter durch.
        int light = Math.round(255 * clamp(1 - 0.36f * near - 0.32f * far, 0, 1));
        picture.setColorFilter(new LightingColorFilter(light << 16 | light << 8 | light, 0));
        canvas.drawBitmap(card, matrix, picture);
    }

    /** Ecken in der Reihenfolge links oben, rechts oben, rechts unten, links unten. */
    private static void quad(float[] points, float left, float right, float topLeft, float topRight,
            float bottomLeft, float bottomRight) {
        points[0] = left;
        points[1] = topLeft;
        points[2] = right;
        points[3] = topRight;
        points[4] = right;
        points[5] = bottomRight;
        points[6] = left;
        points[7] = bottomLeft;
    }

    /** Karte samt Spiegelung als fertiges Bild, damit das Wischen flüssig bleibt. */
    private Bitmap card(Station station) {
        Bitmap ready = cards.get(station);
        if (ready != null) {
            return ready;
        }
        float edge = EDGE * dp;
        float height = CARD_HEIGHT * dp;
        RectF box = new RectF(edge, edge, edge + CARD_WIDTH * dp, edge + height);
        Bitmap front = Bitmap.createBitmap(Math.round(box.right + edge), Math.round(box.bottom),
                Bitmap.Config.ARGB_8888);
        StationCard.draw(getContext(), new Canvas(front), station, box, accent);

        Bitmap all = Bitmap.createBitmap(front.getWidth(),
                Math.round(box.bottom + (GAP + REFLECTION) * dp), Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(all);
        canvas.drawBitmap(front, 0, 0, null);
        float top = box.bottom + GAP * dp;
        canvas.save();
        canvas.clipRect(0, top, all.getWidth(), all.getHeight());
        canvas.translate(0, top + box.bottom);
        canvas.scale(1, -1);
        canvas.drawBitmap(front, 0, 0, null);
        canvas.restore();
        Paint fade = new Paint();
        fade.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.DST_IN));
        fade.setShader(new LinearGradient(0, top, 0, all.getHeight(), Palette.ground(0x42), Palette.ground(0), Shader.TileMode.CLAMP));
        canvas.drawRect(0, top, all.getWidth(), all.getHeight(), fade);
        front.recycle();
        cards.put(station, all);
        return all;
    }

    @Override
    @SuppressLint("ClickableViewAccessibility") // Vor und Zurück gibt es auch als Tasten.
    public boolean onTouchEvent(MotionEvent event) {
        if (stations.isEmpty()) {
            return false;
        }
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                stop();
                velocity = VelocityTracker.obtain();
                velocity.addMovement(event);
                downX = event.getX();
                lastX = downX;
                pressedLong = false;
                postDelayed(longPress, ViewConfiguration.getLongPressTimeout());
                return true;
            case MotionEvent.ACTION_MOVE:
                velocity.addMovement(event);
                if (!dragging && Math.abs(event.getX() - downX) >= slop) {
                    dragging = true;
                    removeCallbacks(longPress);
                    claimTouch();
                }
                if (dragging) {
                    position -= (event.getX() - lastX) / (FIRST_STEP * dp);
                    lastX = event.getX();
                    invalidate();
                }
                return true;
            case MotionEvent.ACTION_UP:
                velocity.addMovement(event);
                velocity.computeCurrentVelocity(1000);
                if (dragging) {
                    land(Math.round(position - velocity.getXVelocity() * FLING_SECONDS / (FIRST_STEP * dp)));
                } else if (!pressedLong) {
                    land(cardAt(event.getX()));
                }
                break;
            default:
                turnTo(goal);
        }
        removeCallbacks(longPress);
        dragging = false;
        velocity.recycle();
        return true;
    }

    private int cardAt(float x) {
        float distance = (x - getWidth() / 2f) / dp;
        int side = Math.abs(distance) < CARD_WIDTH / 2 ? 0 : Math.abs(distance) < FIRST_STEP + 90 ? 1 : 2;
        return Math.round(position) + (distance < 0 ? -side : side);
    }

    private void land(int index) {
        turnTo(stations.size() == 1 ? goal : index);
        if (station(goal).khz != khz) {
            listener.onTune(station(goal).khz);
        }
    }

    private void longPress() {
        pressedLong = true;
        listener.onEdit(station(cardAt(downX)));
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        removeCallbacks(longPress);
    }
}
