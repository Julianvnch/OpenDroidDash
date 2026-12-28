package app.opendroiddash.trips;

import android.content.Context;
import android.graphics.Bitmap;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;

import java.io.IOException;
import java.util.List;

import app.opendroiddash.R;
import app.opendroiddash.fuel.FuelActivity;
import app.opendroiddash.fuel.TripCost;
import app.opendroiddash.street.StreetInfo;
import app.opendroiddash.street.Streets;
import app.opendroiddash.ui.BaseActivity;
import app.opendroiddash.ui.TileDrawable;
import app.opendroiddash.util.Background;
import app.opendroiddash.util.Words;

/** Zeigt je Seite eine Fahrt: Strecke auf der Karte, Werte und Tempoverlauf. */
public final class TripsActivity extends BaseActivity {
    private static final long REFRESH_MS = 5000;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable refresh = this::load;
    /** Beginn der gezeigten Fahrt, 0 = die neueste. */
    private long selected;
    private long newer;
    private long older;

    /** Alles für eine Seite, im Hintergrund zusammengestellt. */
    private static final class Page {
        Trip trip;
        int index;
        int count;
        long newer;
        long older;
        boolean live;
        String route;
        Bitmap map;
        double cost;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_trips);
        findViewById(R.id.previous).setOnClickListener(v -> select(newer));
        findViewById(R.id.next).setOnClickListener(v -> select(older));
        findViewById(R.id.fuel).setOnClickListener(v -> openPage(FuelActivity.class));
        findViewById(R.id.delete).setOnClickListener(v -> askDelete(true));
        findViewById(R.id.confirm).setOnClickListener(v -> askDelete(false));
        findViewById(R.id.confirm_no).setOnClickListener(v -> askDelete(false));
        findViewById(R.id.confirm_yes).setOnClickListener(v -> delete());
        TileDrawable.setActive(findViewById(R.id.confirm_yes), true);
        name(R.id.row_way, R.string.trip_way);
        name(R.id.row_time, R.string.trip_time);
        name(R.id.row_average, R.string.trip_average);
        name(R.id.row_max, R.string.trip_max);
        name(R.id.row_standing, R.string.trip_standing);
        name(R.id.row_cost, R.string.trip_cost);
        findViewById(R.id.row_cost).setOnClickListener(v -> openPage(FuelActivity.class));
    }

    /** Kein Eintrag der Symbolleiste. */
    @Override
    protected int railItem() {
        return 0;
    }

    @Override
    protected void onStart() {
        super.onStart();
        load();
    }

    @Override
    protected void onStop() {
        super.onStop();
        handler.removeCallbacks(refresh);
    }

    private void select(long start) {
        selected = start;
        load();
    }

    private void load() {
        handler.removeCallbacks(refresh);
        Context app = getApplicationContext();
        long wanted = selected;
        int accent = look().accent;
        float density = getResources().getDisplayMetrics().density;
        int width = getResources().getDimensionPixelSize(R.dimen.trip_map_width);
        int height = getResources().getDimensionPixelSize(R.dimen.trip_map_height);
        Background.run(() -> read(app, wanted, width, height, density, accent), page -> {
            if (!isDestroyed() && wanted == selected) {
                show(page);
            }
        });
    }

    private static Page read(Context context, long wanted, int width, int height, float density, int accent) {
        TripFiles files = TripService.files(context);
        TripService.Live live = TripService.live();
        Page page = new Page();
        try {
            List<Long> starts = files.list();
            // Nur die neueste kann noch zu kurz sein, ältere räumt der TripRecorder weg.
            if (!starts.isEmpty() && (live == null || live.start != starts.get(0))
                    && files.read(starts.get(0)).meters < Trip.MIN_METERS) {
                starts.remove(0);
            }
            page.count = starts.size();
            if (starts.isEmpty()) {
                return page;
            }
            page.index = Math.max(0, starts.indexOf(wanted));
            page.newer = page.index > 0 ? starts.get(page.index - 1) : 0;
            page.older = page.index < page.count - 1 ? starts.get(page.index + 1) : 0;
            Trip trip = files.read(starts.get(page.index));
            if (trip.size > 0) {
                page.live = live != null && live.start == trip.start;
                page.route = route(context, trip);
                page.map = TripMap.draw(trip, Streets.map(context), width, height, density, accent);
                page.cost = TripCost.load(context).of(trip.start, trip.meters);
                page.trip = trip;
            }
        } catch (IOException e) {
            Log.w("OpenDroidDash", "Fahrt nicht lesbar", e);
        }
        return page;
    }

    /** Innerhalb einer Stadt die Straßen, sonst die Orte. */
    private static String route(Context context, Trip trip) {
        int last = trip.size - 1;
        StreetInfo from = Streets.at(context, trip.lat[0] / 1e6, trip.lon[0] / 1e6);
        StreetInfo to = Streets.at(context, trip.lat[last] / 1e6, trip.lon[last] / 1e6);
        String fromCity = from.place.split(" · ")[0];
        String toCity = to.place.split(" · ")[0];
        boolean cities = !fromCity.isEmpty() && !toCity.isEmpty() && !fromCity.equals(toCity);
        String start = cities ? fromCity : from.street;
        String end = cities ? toCity : to.street;
        if (start.isEmpty() || start.equals(end)) {
            return end;
        }
        return end.isEmpty() ? start : start + " → " + end;
    }

    private void show(Page page) {
        boolean found = page.trip != null;
        findViewById(R.id.trip).setVisibility(found ? View.VISIBLE : View.GONE);
        findViewById(R.id.empty).setVisibility(page.count == 0 ? View.VISIBLE : View.GONE);
        int browse = page.count == 0 ? View.GONE : View.VISIBLE;
        findViewById(R.id.page_number).setVisibility(browse);
        findViewById(R.id.previous).setVisibility(browse);
        findViewById(R.id.next).setVisibility(browse);
        // Die laufende Fahrt wird noch geschrieben.
        findViewById(R.id.delete).setVisibility(page.live ? View.GONE : browse);
        newer = page.newer;
        older = page.older;
        arrow(R.id.previous, newer != 0);
        arrow(R.id.next, older != 0);
        ((TextView) findViewById(R.id.page_number)).setText(
                getString(R.string.page_of, page.index + 1, page.count));
        TextView route = findViewById(R.id.route);
        route.setVisibility(found && !page.route.isEmpty() ? View.VISIBLE : View.GONE);
        TextView title = findViewById(R.id.title);
        if (!found) {
            title.setText(R.string.trips);
            return;
        }
        Trip trip = page.trip;
        selected = page.live && page.index == 0 ? 0 : trip.start;
        title.setText(page.live ? getString(R.string.trip_now) : date(trip.start));
        route.setText(page.route);
        ((ImageView) findViewById(R.id.map)).setImageBitmap(page.map);
        value(R.id.row_way, TripTexts.kilometers(trip.meters));
        value(R.id.row_time, TripTexts.duration(trip.duration()));
        value(R.id.row_average, trip.averageKmh() + " km/h");
        value(R.id.row_max, trip.maxKmh + " km/h");
        value(R.id.row_standing, TripTexts.duration(trip.standingSeconds));
        value(R.id.row_cost, TripCost.text(page.cost));
        ((SpeedChart) findViewById(R.id.chart)).show(trip, look().accent);
        if (page.live) {
            handler.postDelayed(refresh, REFRESH_MS);
        }
    }

    private static String date(long time) {
        return Words.day(Words.pattern("EEEMMMMd"), time) + ", " + Words.date("HH:mm", time);
    }

    private void askDelete(boolean visible) {
        findViewById(R.id.confirm).setVisibility(visible ? View.VISIBLE : View.GONE);
    }

    private void delete() {
        askDelete(false);
        Context app = getApplicationContext();
        long start = selected;
        long next = older != 0 ? older : newer;
        Background.run(() -> {
            try {
                TripService.files(app).delete(start);
            } catch (IOException e) {
                Log.w("OpenDroidDash", "Fahrt bleibt im Monatsrückblick", e);
            }
            return null;
        }, done -> {
            if (!isDestroyed()) {
                select(next);
            }
        });
    }

    @Override
    public void onBackPressed() {
        if (findViewById(R.id.confirm).getVisibility() == View.VISIBLE) {
            askDelete(false);
        } else {
            super.onBackPressed();
        }
    }

    private void arrow(int id, boolean enabled) {
        View arrow = findViewById(id);
        arrow.setEnabled(enabled);
        arrow.setAlpha(enabled ? 1 : 0.35f);
    }

    private void name(int row, int name) {
        ((TextView) findViewById(row).findViewById(R.id.value_name)).setText(name);
    }

    private void value(int row, String value) {
        ((TextView) findViewById(row).findViewById(R.id.value)).setText(value);
    }
}
