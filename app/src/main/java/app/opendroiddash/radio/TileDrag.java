package app.opendroiddash.radio;

import android.annotation.SuppressLint;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;

import java.util.List;

import app.opendroiddash.ui.TileDrawable;

/** Ordnet die Sender der Liste um: Taste halten, verschieben, loslassen. Die anderen rücken währenddessen nach. */
final class TileDrag implements View.OnTouchListener {
    interface Listener {
        void onMoved(int from, int to);

        /** Gehalten, aber nicht verschoben. */
        void onHeld(int index);
    }

    private static final float LIFTED_SCALE = 1.06f;
    private static final long SHIFT_MS = 160;

    private final List<View> tiles;
    private final Listener listener;
    /** Nur die ersten Tasten sind belegt. */
    private int count;
    private int from = -1;
    private int to;
    private boolean moved;
    private float touchX;
    private float touchY;

    TileDrag(List<View> tiles, Listener listener) {
        this.tiles = tiles;
        this.listener = listener;
    }

    void setCount(int count) {
        this.count = count;
    }

    /** Nach langem Druck: Ab jetzt folgt die Taste dem Finger. */
    void lift(int index) {
        from = index;
        to = index;
        moved = false;
        View tile = tiles.get(index);
        tile.getParent().requestDisallowInterceptTouchEvent(true);
        tile.setScaleX(LIFTED_SCALE);
        tile.setScaleY(LIFTED_SCALE);
        raise(tile, 1);
        TileDrawable.setLifted(tile, true);
    }

    /** Über die Nachbarn in der eigenen und in den anderen Reihen. */
    private static void raise(View tile, float z) {
        tile.setTranslationZ(z);
        ((View) tile.getParent()).setTranslationZ(z);
    }

    @Override
    @SuppressLint("ClickableViewAccessibility") // Tippen und Halten verarbeitet die Taste weiter selbst.
    public boolean onTouch(View view, MotionEvent event) {
        int action = event.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN) {
            touchX = event.getRawX();
            touchY = event.getRawY();
        } else if (from >= 0 && action == MotionEvent.ACTION_MOVE) {
            follow(event.getRawX() - touchX, event.getRawY() - touchY);
        } else if (from >= 0 && action == MotionEvent.ACTION_UP) {
            int start = from;
            boolean held = !moved;
            release();
            if (held) {
                listener.onHeld(start);
            } else if (to != start) {
                listener.onMoved(start, to);
            }
        } else if (action == MotionEvent.ACTION_CANCEL) {
            release();
        }
        return false;
    }

    private void follow(float x, float y) {
        View tile = tiles.get(from);
        if (!moved && Math.hypot(x, y) < ViewConfiguration.get(tile.getContext()).getScaledTouchSlop()) {
            return;
        }
        moved = true;
        tile.setTranslationX(x);
        tile.setTranslationY(y);
        int nearest = from;
        double best = Double.MAX_VALUE;
        for (int i = 0; i < count; i++) {
            double distance = Math.hypot(left(from) + x - left(i), top(from) + y - top(i));
            if (distance < best) {
                best = distance;
                nearest = i;
            }
        }
        if (nearest != to) {
            to = nearest;
            makeRoom();
        }
    }

    private void makeRoom() {
        for (int i = 0; i < count; i++) {
            if (i != from) {
                int place = i > from && i <= to ? i - 1 : i < from && i >= to ? i + 1 : i;
                tiles.get(i).animate().translationX(left(place) - left(i)).translationY(top(place) - top(i))
                        .setDuration(SHIFT_MS);
            }
        }
    }

    private void release() {
        if (from < 0) {
            return;
        }
        for (View tile : tiles) {
            tile.animate().cancel();
            tile.setTranslationX(0);
            tile.setTranslationY(0);
        }
        View tile = tiles.get(from);
        tile.setScaleX(1);
        tile.setScaleY(1);
        raise(tile, 0);
        TileDrawable.setLifted(tile, false);
        from = -1;
    }

    private float left(int index) {
        return tiles.get(index).getLeft();
    }

    private float top(int index) {
        return ((View) tiles.get(index).getParent()).getTop();
    }
}
