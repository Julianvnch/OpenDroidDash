package app.opendroiddash.sport;

import android.Manifest;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.os.Build;
import android.os.Bundle;
import android.os.SystemClock;
import android.view.View;
import android.widget.TextView;


import app.opendroiddash.R;
import app.opendroiddash.speed.SpeedLogic;
import app.opendroiddash.ui.BaseActivity;
import app.opendroiddash.ui.Palette;
import app.opendroiddash.ui.TileDrawable;
import app.opendroiddash.util.Words;

/** Stoppuhr: misst 0 auf 100 km/h von selbst per GPS oder Runden von Hand. */
public final class StopwatchActivity extends BaseActivity implements LocationListener {
    /** Jedes zweite Bild des Bildschirms, und nur solange eine Zeit läuft. */
    private static final long FRAME_DELAY_MS = 30;
    private static final long GPS_LOST_MS = 4000;
    private static final long DELETE_MS = 4000;
    private static final int[] LAP_ROWS = {R.id.lap_1, R.id.lap_2, R.id.lap_3, R.id.lap_4};

    private final Sprint sprint = new Sprint();
    private final LapWatch watch = LapWatch.SHARED;
    private final Runnable frame = this::advance;
    private final Runnable gpsLost = () -> {
        kmh = -1;
        showAll();
    };
    private final Runnable forgetDelete = () -> {
        deleting = false;
        showAll();
    };
    private SharedPreferences prefs;
    private LocationManager manager;
    private DialView dial;
    private boolean laps;
    private boolean deleting;
    /** -1 = kein GPS. */
    private int kmh = -1;
    /** Zeigt bei laufendem Versuch, wie viel GPS-Zeit seit dem letzten Wert vergangen ist. */
    private long receivedAt;
    private long receivedGps;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_stopwatch);
        prefs = getSharedPreferences("sprint", MODE_PRIVATE);
        manager = (LocationManager) getSystemService(LOCATION_SERVICE);
        dial = findViewById(R.id.dial);
        dial.setAccent(look().accent);
        laps = prefs.getBoolean("laps", false);
        tab(R.id.tab_sprint, R.string.sprint, false);
        tab(R.id.tab_laps, R.string.laps, true);
        findViewById(R.id.delete).setOnClickListener(v -> deleteBest());
        findViewById(R.id.toggle).setOnClickListener(v -> {
            watch.toggle(SystemClock.elapsedRealtime());
            showAll();
        });
        findViewById(R.id.lap).setOnClickListener(v -> {
            if (watch.isRunning()) {
                watch.lap(SystemClock.elapsedRealtime());
            } else {
                watch.reset();
            }
            showAll();
        });
    }

    /** Kein Eintrag der Symbolleiste. */
    @Override
    protected int railItem() {
        return 0;
    }

    @Override
    protected void onStart() {
        super.onStart();
        if ((Build.VERSION.SDK_INT < 23 || checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)
                == PackageManager.PERMISSION_GRANTED) && manager.getAllProviders().contains(LocationManager.GPS_PROVIDER)) {
            // So oft, wie der Empfänger kann.
            manager.requestLocationUpdates(LocationManager.GPS_PROVIDER, 0, 0, this);
        }
        showAll();
    }

    @Override
    protected void onStop() {
        super.onStop();
        manager.removeUpdates(this);
        dial.removeCallbacks(frame);
        dial.removeCallbacks(gpsLost);
        dial.removeCallbacks(forgetDelete);
        deleting = false;
        kmh = -1;
    }

    private void tab(int id, int name, boolean laps) {
        TextView tab = findViewById(id);
        tab.setText(name);
        tab.setOnClickListener(v -> {
            this.laps = laps;
            prefs.edit().putBoolean("laps", laps).apply();
            showAll();
        });
    }

    @Override
    public void onLocationChanged(Location location) {
        if (!location.hasSpeed()) {
            return;
        }
        kmh = SpeedLogic.toKmh(location.getSpeed());
        receivedAt = SystemClock.elapsedRealtime();
        receivedGps = location.getTime();
        dial.removeCallbacks(gpsLost);
        dial.postDelayed(gpsLost, GPS_LOST_MS);
        Sprint.State before = sprint.state;
        float half = sprint.half;
        sprint.add(location.getTime(), location.getSpeed());
        if (half == 0 && sprint.half > 0) {
            save("half", sprint.half);
        }
        if (before == Sprint.State.RUNNING && sprint.state == Sprint.State.DONE) {
            save("full", sprint.full);
        }
        showAll();
    }

    private void save(String mark, float seconds) {
        float best = prefs.getFloat(mark + "_best", 0);
        prefs.edit().putFloat(mark + "_last", seconds)
                .putFloat(mark + "_best", best == 0 ? seconds : Math.min(best, seconds)).apply();
    }

    /** Erst der zweite Tipp löscht. */
    private void deleteBest() {
        dial.removeCallbacks(forgetDelete);
        if (deleting) {
            boolean laps = this.laps;
            prefs.edit().clear().putBoolean("laps", laps).apply();
        } else {
            dial.postDelayed(forgetDelete, DELETE_MS);
        }
        deleting = !deleting;
        showAll();
    }

    private void advance() {
        showDial();
        if (laps ? watch.isRunning() : sprint.state == Sprint.State.RUNNING) {
            dial.postOnAnimationDelayed(frame, FRAME_DELAY_MS);
        }
    }

    private void showDial() {
        long now = SystemClock.elapsedRealtime();
        if (laps) {
            dial.show(watch.time(now), watch.laps.isEmpty() ? "" : DialView.text(watch.lapTime(now)));
            return;
        }
        long time = sprint.state == Sprint.State.RUNNING
                ? Math.max(0, Math.round(receivedGps + (now - receivedAt) - sprint.startMs))
                : sprint.state == Sprint.State.ABORTED || sprint.full == 0 ? 0 : Math.round(sprint.full * 10) * 100L; // gerundet wie in der Tabelle
        dial.show(time, kmh < 0 ? getString(R.string.sprint_no_gps) : kmh + " km/h");
    }

    private void showAll() {
        TileDrawable.setActive(findViewById(R.id.tab_sprint), !laps);
        TileDrawable.setActive(findViewById(R.id.tab_laps), laps);
        findViewById(R.id.sprint_side).setVisibility(laps ? View.GONE : View.VISIBLE);
        findViewById(R.id.laps_side).setVisibility(laps ? View.VISIBLE : View.GONE);
        findViewById(R.id.delete).setVisibility(!laps && prefs.contains("half_best") ? View.VISIBLE : View.GONE);
        TileDrawable.setActive(findViewById(R.id.delete), deleting);
        text(findViewById(R.id.state), state());
        if (laps) {
            showLaps();
        } else {
            showResult(R.id.half_last, "half_last");
            showResult(R.id.half_best, "half_best");
            showResult(R.id.full_last, "full_last");
            showResult(R.id.full_best, "full_best");
        }
        dial.removeCallbacks(frame);
        advance();
    }

    private String state() {
        if (deleting) {
            return getString(R.string.best_delete_again);
        }
        if (laps) {
            return "";
        }
        if (kmh < 0) {
            return getString(R.string.sprint_no_gps);
        }
        switch (sprint.state) {
            case READY:
                return getString(R.string.sprint_ready);
            case RUNNING:
                return getString(R.string.sprint_running);
            case DONE:
                return getString(R.string.sprint_done);
            case ABORTED:
                return getString(R.string.sprint_aborted);
            default:
                return getString(R.string.sprint_wait);
        }
    }

    private void showResult(int id, String key) {
        float seconds = prefs.getFloat(key, 0);
        text(findViewById(id), seconds == 0 ? "–" : Words.format("%.1f s", seconds));
    }

    /** Mit jedem GPS-Wert wird alles neu gezeigt; unveränderter Text soll dabei nichts kosten. */
    private static void text(TextView view, String text) {
        if (!text.contentEquals(view.getText())) {
            view.setText(text);
        }
    }

    /** Die letzten vier Runden, die neueste oben. Die schnellste ist hervorgehoben. */
    private void showLaps() {
        TextView toggle = findViewById(R.id.toggle);
        text(toggle, getString(watch.isRunning() ? R.string.stop : R.string.start));
        TileDrawable.setActive(toggle, !watch.isRunning());
        TextView lap = findViewById(R.id.lap);
        text(lap, getString(watch.isRunning() || watch.isEmpty() ? R.string.lap : R.string.reset));
        lap.setEnabled(!watch.isEmpty());
        lap.setAlpha(watch.isEmpty() ? 0.35f : 1);
        int best = watch.best();
        for (int i = 0; i < LAP_ROWS.length; i++) {
            View row = findViewById(LAP_ROWS[i]);
            int index = watch.laps.size() - 1 - i;
            row.setVisibility(index < 0 ? View.INVISIBLE : View.VISIBLE);
            if (index >= 0) {
                TextView value = row.findViewById(R.id.value);
                text(row.findViewById(R.id.value_name), getString(R.string.lap_number, index + 1));
                text(value, DialView.text(watch.laps.get(index)));
                value.setTextColor(index == best && watch.laps.size() > 1 ? look().accent : Palette.text());
            }
        }
    }

    @Override
    public void onProviderEnabled(String provider) {
    }

    @Override
    public void onProviderDisabled(String provider) {
    }

    /** Muss vor Android 11 vorhanden sein, sonst stürzt die App beim Aufruf ab. */
    @Override
    @SuppressWarnings("deprecation")
    public void onStatusChanged(String provider, int status, Bundle extras) {
    }
}
