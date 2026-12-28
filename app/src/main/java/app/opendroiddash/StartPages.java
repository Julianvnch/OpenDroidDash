package app.opendroiddash;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.content.Context;
import android.content.SharedPreferences;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.animation.DecelerateInterpolator;

/**
 * Zwei Ansichten der Startseite: Auto und Karte. Waagerechtes Wischen blendet zwischen beiden um, Tempo, Straße und
 * Felder bleiben stehen.
 */
final class StartPages {
    enum Touch { OTHER, STARTED, DRAGGING }

    interface MapSwitch {
        void onMapVisible(boolean visible);
    }

    private static final long SETTLE_MS = 260;
    /** Weg des Fingers für einen ganzen Wechsel. */
    private static final float WAY_DP = 420;
    private static final float FAR = 0.25f;
    private static final float FAST_DP_PER_SECOND = 400;
    private static final float CAR_SHIFT_DP = 220;
    private static final String KEY_MAP = "map";

    private final SharedPreferences prefs;
    private final View[] car;
    private final View map;
    private final View[] marks;
    private final MapSwitch mapSwitch;
    private final float density;
    private final int slop;
    private ValueAnimator settling;
    private boolean onMap;
    /** 0 = Auto, 1 = Karte. */
    private float progress;
    private float downX;
    private float downY;
    private float downProgress;
    private long downAt;
    private boolean dragging;
    private boolean ignoring;

    StartPages(Context context, View[] car, View map, View[] marks, MapSwitch mapSwitch) {
        this.car = car;
        this.map = map;
        this.marks = marks;
        this.mapSwitch = mapSwitch;
        prefs = context.getSharedPreferences("start", Context.MODE_PRIVATE);
        density = context.getResources().getDisplayMetrics().density;
        slop = ViewConfiguration.get(context).getScaledPagingTouchSlop();
        onMap = prefs.getBoolean(KEY_MAP, false);
    }

    /** Zeigt sofort das Auto, etwa für die Begrüßung. Die gewählte Ansicht bleibt gemerkt. */
    void showCar() {
        cancelSettling();
        show(0);
    }

    /** Kehrt zur gewählten Ansicht zurück. */
    void restore() {
        settle();
    }

    void stop() {
        cancelSettling();
        dragging = false;
        progress = onMap ? 1 : 0;
        show(progress);
        mapSwitch.onMapVisible(false);
    }

    /** @return STARTED, sobald aus der Berührung ein Wischen wird */
    Touch touch(MotionEvent event) {
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downX = event.getX();
                downY = event.getY();
                downAt = event.getEventTime();
                dragging = false;
                ignoring = false;
                return Touch.OTHER;
            case MotionEvent.ACTION_MOVE:
                float x = event.getX() - downX;
                float y = event.getY() - downY;
                if (dragging) {
                    show(Math.max(0, Math.min(1, downProgress - x / (WAY_DP * density))));
                    return Touch.DRAGGING;
                }
                if (ignoring || Math.max(Math.abs(x), Math.abs(y)) < slop) {
                    return Touch.OTHER;
                }
                if (Math.abs(x) < 1.5f * Math.abs(y)) {
                    ignoring = true;
                    return Touch.OTHER;
                }
                dragging = true;
                downX = event.getX();
                cancelSettling();
                downProgress = progress;
                return Touch.STARTED;
            default:
                if (!dragging) {
                    return Touch.OTHER;
                }
                dragging = false;
                if (event.getActionMasked() == MotionEvent.ACTION_UP) {
                    float way = event.getX() - downX;
                    float speed = way / density * 1000 / Math.max(1, event.getEventTime() - downAt);
                    float reached = downProgress - way / (WAY_DP * density);
                    choose(Math.abs(speed) > FAST_DP_PER_SECOND ? speed < 0 : onMap ? reached > 1 - FAR : reached > FAR);
                }
                settle();
                return Touch.DRAGGING;
        }
    }

    private void choose(boolean map) {
        if (map != onMap) {
            onMap = map;
            prefs.edit().putBoolean(KEY_MAP, map).apply();
        }
    }

    private void settle() {
        cancelSettling();
        float target = onMap ? 1 : 0;
        if (progress == target) {
            show(target);
            return;
        }
        settling = ValueAnimator.ofFloat(progress, target);
        settling.setDuration(SETTLE_MS);
        settling.setInterpolator(new DecelerateInterpolator());
        settling.addUpdateListener(animator -> show((float) animator.getAnimatedValue()));
        settling.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator animation) {
                settling = null;
            }
        });
        settling.start();
    }

    private void cancelSettling() {
        if (settling != null) {
            settling.cancel();
            settling = null;
        }
    }

    private void show(float progress) {
        this.progress = progress;
        for (View view : car) {
            view.setVisibility(progress == 1 ? View.INVISIBLE : View.VISIBLE);
            view.setAlpha(1 - progress);
        }
        car[0].setTranslationX(-progress * CAR_SHIFT_DP * density);
        map.setVisibility(progress == 0 ? View.INVISIBLE : View.VISIBLE);
        map.setAlpha(progress);
        map.setTranslationX((1 - progress) * CAR_SHIFT_DP * density);
        marks[0].setAlpha(1 - 0.65f * progress);
        marks[1].setAlpha(0.35f + 0.65f * progress);
        mapSwitch.onMapVisible(progress > 0);
    }
}
