package app.opendroiddash.trips;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.Shader;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;

import java.io.IOException;
import java.util.List;
import java.util.Map;

import app.opendroiddash.R;
import app.opendroiddash.fuel.FuelActivity;
import app.opendroiddash.fuel.TripCost;
import app.opendroiddash.map.LiveMapView;
import app.opendroiddash.map.MapCanvas;
import app.opendroiddash.street.DrivenRoads;
import app.opendroiddash.street.StreetMap;
import app.opendroiddash.street.Streets;
import app.opendroiddash.ui.BaseActivity;
import app.opendroiddash.ui.Fonts;
import app.opendroiddash.util.Background;
import app.opendroiddash.util.Words;

/** „Meine Straßen“: alle gefahrenen Straßen leuchten auf der Karte, dazu der Anteil an der eigenen Stadt und ein Monatsrückblick. */
public final class RoadsActivity extends BaseActivity {
    private static final double NEAR_METERS = 5000;

    private static final int[] FAR_ROADS = {0xFF22262E, 0xFF3A414D, 0xFF4A5362, 0xFF5D687B};
    private static final float[] FAR_WIDTHS = {0.7f, 1.2f, 1.6f, 2.2f};
    private static final float[] FAR_DRIVEN = {1.8f, 2.2f, 2.6f, 3f};
    private static final int[] NEAR_ROADS = {0xFF2A303A, 0xFF3F4755, 0xFF525C6D, 0xFF667286};
    private static final float[] NEAR_WIDTHS = {1.6f, 2.6f, 3.4f, 4.6f};
    private static final float[] NEAR_DRIVEN = {2.8f, 3.4f, 4.2f, 5.2f};

    /** Karte ohne gefahrene Straßen. Sie zu zeichnen dauert, deshalb bleibt sie bis zum Verlassen der Seite liegen. */
    private Bitmap cityStreets;
    private boolean near;
    private int back;
    private int maxBack;

    private static final class Page {
        double driven;
        double city;
        Month month;
        double newMeters;
        double cost;
        int maxBack;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_roads);
        findViewById(R.id.zoom).setOnClickListener(v -> toggleZoom());
        findViewById(R.id.map).setOnClickListener(v -> toggleZoom());
        findViewById(R.id.previous).setOnClickListener(v -> selectMonth(back + 1));
        findViewById(R.id.next).setOnClickListener(v -> selectMonth(back - 1));
        ((TextView) findViewById(R.id.percent)).setTypeface(Fonts.light(this));
        findViewById(R.id.progress).setPivotX(0);
        name(R.id.row_way, R.string.trip_way);
        name(R.id.row_cost, R.string.trip_cost);
        findViewById(R.id.row_cost).setOnClickListener(v -> openPage(FuelActivity.class));
        name(R.id.row_count, R.string.trips);
        name(R.id.row_longest, R.string.month_longest);
        name(R.id.row_new, R.string.month_new);
    }

    /** Kein Eintrag der Symbolleiste. */
    @Override
    protected int railItem() {
        return 0;
    }

    @Override
    protected void onStart() {
        super.onStart();
        loadNumbers();
        loadMap();
    }

    private void toggleZoom() {
        near = !near;
        loadMap();
    }

    private void selectMonth(int back) {
        this.back = back;
        loadNumbers();
    }

    private void loadNumbers() {
        Context app = getApplicationContext();
        int back = this.back;
        Background.run(() -> read(app, back), page -> {
            if (!isDestroyed() && back == this.back) {
                show(page);
            }
        });
    }

    private static Page read(Context context, int back) {
        Page page = new Page();
        TripFiles files = TripService.files(context);
        Map<Long, TripLog.Entry> trips = files.log().read();
        List<Long> starts = files.list();
        if (!starts.isEmpty()) {
            // Die neueste Fahrt kann noch laufen und steht erst nach der nächsten in der Übersicht.
            try {
                Trip last = files.read(starts.get(0));
                if (last.meters >= Trip.MIN_METERS) {
                    trips.put(last.start, new TripLog.Entry(last.meters, last.duration()));
                }
            } catch (IOException e) {
                Log.w("OpenDroidDash", "Fahrt nicht lesbar", e);
            }
        }
        long now = System.currentTimeMillis();
        page.month = new Month(now, back);
        page.month.addAll(trips);
        TripCost cost = TripCost.load(context);
        for (Map.Entry<Long, TripLog.Entry> trip : trips.entrySet()) {
            if (page.month.contains(trip.getKey())) {
                page.cost += cost.of(trip.getKey(), trip.getValue().meters);
            }
        }
        long first = trips.isEmpty() ? now : trips.keySet().iterator().next();
        while (new Month(now, page.maxBack).from > first && page.maxBack < 600) {
            page.maxBack++;
        }
        page.city = Streets.cityMeters(context);
        DrivenRoads roads = Streets.driven(context);
        if (roads != null) {
            page.driven = roads.cityMeters();
            page.newMeters = roads.newMeters(page.month.from, page.month.to);
        }
        return page;
    }

    private void show(Page page) {
        double part = page.city == 0 ? 0 : page.driven / page.city;
        ((TextView) findViewById(R.id.percent)).setText(percent(part));
        ((TextView) findViewById(R.id.driven)).setText(getString(R.string.roads_of_city,
                kilometers(page.driven), kilometers(page.city), Streets.cityName(this)));
        findViewById(R.id.progress).setScaleX((float) Math.max(page.driven > 0 ? 0.01 : 0, Math.min(1, part)));
        maxBack = page.maxBack;
        arrow(R.id.previous, back < maxBack);
        arrow(R.id.next, back > 0);
        Month month = page.month;
        ((TextView) findViewById(R.id.month)).setText(
                Words.date("LLLL yyyy", month.from));
        value(R.id.row_way, TripTexts.kilometers(month.meters));
        value(R.id.row_cost, TripCost.text(page.cost));
        value(R.id.row_count, month.trips == 0 ? "–" : month.trips + " · " + TripTexts.duration(month.seconds));
        value(R.id.row_longest, month.trips == 0 ? "–" : TripTexts.kilometers(month.longestMeters) + " · "
                + Words.date(Words.pattern("MMMd"), month.longestStart));
        value(R.id.row_new, TripTexts.kilometers(page.newMeters));
    }

    /** Am Anfang zählt jede Straße, deshalb unter zehn Prozent mit Nachkommastellen. */
    static String percent(double part) {
        double percent = part * 100;
        int digits = percent == 0 || percent >= 10 ? 0 : percent < 1 ? 2 : 1;
        return Words.format("%." + digits + "f %%", percent);
    }

    private static String kilometers(double meters) {
        return Words.format(meters < 9950 ? "%,.1f" : "%,.0f", meters / 1000);
    }

    private void loadMap() {
        Context app = getApplicationContext();
        boolean near = this.near;
        int width = getResources().getDimensionPixelSize(R.dimen.roads_map_width);
        int height = getResources().getDimensionPixelSize(R.dimen.roads_map_height);
        float density = getResources().getDisplayMetrics().density;
        int accent = look().accent;
        double[] place = near ? LiveMapView.place(app) : null;
        Bitmap streets = near ? null : cityStreets;
        Background.run(() -> {
            StreetMap map = Streets.map(app);
            if (map == null) {
                return null;
            }
            double[] area = near ? new double[]{place[0], place[1], NEAR_METERS} : Streets.cityArea(app, map);
            Bitmap base = streets == null ? drawStreets(map, area, near, width, height, density) : streets;
            return new Bitmap[]{base, drawDriven(map, Streets.driven(app), base, area, near, accent, density)};
        }, bitmaps -> {
            if (bitmaps == null || isDestroyed() || near != this.near) {
                return;
            }
            if (!near) {
                cityStreets = bitmaps[0];
            }
            ((ImageView) findViewById(R.id.map)).setImageBitmap(bitmaps[1]);
            ((ImageView) findViewById(R.id.zoom)).setImageResource(near ? R.drawable.ic_zoom_out : R.drawable.ic_zoom_in);
            findViewById(R.id.zoom).setContentDescription(
                    near ? getString(R.string.roads_whole_city, Streets.cityName(app)) : getString(R.string.roads_near));
        });
    }

    /** @param area Breite und Länge der Mitte, Ausdehnung in Metern */
    private static MapCanvas canvas(Bitmap bitmap, double[] area) {
        return new MapCanvas(new Canvas(bitmap), bitmap.getWidth(), bitmap.getHeight(), area[0], area[1],
                Math.min(bitmap.getWidth(), bitmap.getHeight()) / area[2]);
    }

    private static Bitmap drawStreets(StreetMap map, double[] area, boolean near, int width, int height,
            float density) {
        Bitmap bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        canvas(bitmap, area).drawStreets(map, StreetMap.MINOR, null, near ? NEAR_ROADS : FAR_ROADS,
                scaled(near ? NEAR_WIDTHS : FAR_WIDTHS, density));
        return bitmap;
    }

    /** Legt die gefahrenen Straßen leuchtend auf eine Kopie der Karte. */
    private static Bitmap drawDriven(StreetMap map, DrivenRoads driven, Bitmap base, double[] area, boolean near,
            int accent, float density) {
        Bitmap bitmap = base.copy(Bitmap.Config.ARGB_8888, true);
        if (!driven.isEmpty()) {
            MapCanvas canvas = canvas(bitmap, area);
            StreetMap.Filter filter = driven.filter();
            float[] widths = scaled(near ? NEAR_DRIVEN : FAR_DRIVEN, density);
            canvas.drawStreets(map, StreetMap.MINOR, filter, same(0x30000000 | accent & 0xFFFFFF), scaled(widths, 4));
            canvas.drawStreets(map, StreetMap.MINOR, filter, same(accent), widths);
        }
        fadeEdges(bitmap, 36 * density);
        if (!map.isDemo()) {
            MapCanvas.drawCredit(new Canvas(bitmap), bitmap.getWidth(), bitmap.getHeight(), density);
        }
        return bitmap;
    }

    private static void fadeEdges(Bitmap bitmap, float fade) {
        Canvas canvas = new Canvas(bitmap);
        int width = bitmap.getWidth();
        int height = bitmap.getHeight();
        Paint paint = new Paint();
        paint.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.DST_IN));
        for (float[] edge : new float[][]{{0, 0, fade, 0}, {width, 0, width - fade, 0}, {0, 0, 0, fade},
                {0, height, 0, height - fade}}) {
            paint.setShader(new LinearGradient(edge[0], edge[1], edge[2], edge[3], 0, 0xFF000000,
                    Shader.TileMode.CLAMP));
            canvas.drawRect(0, 0, width, height, paint);
        }
    }

    private static int[] same(int color) {
        return new int[]{color, color, color, color};
    }

    private static float[] scaled(float[] widths, float factor) {
        float[] scaled = new float[widths.length];
        for (int i = 0; i < widths.length; i++) {
            scaled[i] = widths[i] * factor;
        }
        return scaled;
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
