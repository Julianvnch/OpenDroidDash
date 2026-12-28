package app.opendroiddash.apps;

import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.text.Collator;
import java.util.ArrayList;
import java.util.List;

import app.opendroiddash.R;
import app.opendroiddash.fields.Field;
import app.opendroiddash.fuel.FuelActivity;
import app.opendroiddash.sound.SoundActivity;
import app.opendroiddash.sport.StopwatchActivity;
import app.opendroiddash.trips.RoadsActivity;
import app.opendroiddash.ui.BaseActivity;
import app.opendroiddash.ui.PagerView;
import app.opendroiddash.util.Background;
import app.opendroiddash.util.Launch;

/**
 * Seitenweise Übersicht aller startbaren Apps zum Wischen. Mit {@link #pickFor} geöffnet, belegt ein Tipp ein
 * Feld der Startseite, statt die App zu starten.
 */
public final class AppsActivity extends BaseActivity {
    private static final String EXTRA_FIELD = "field";
    private static final String EXTRA_MISSING = "missing";
    private static final String STATE_PAGE = "page";
    private static final int ROWS = 2;
    private static final int MIN_TILE_DP = 220;

    private final List<Item> items = new ArrayList<>();
    private Field pickField;
    private PagerView pager;
    private int columns;
    private int page;

    /** Ein Eintrag: entweder eine App oder eine Funktion von OpenDroidDash. */
    private static final class Item {
        final String label;
        final Bitmap icon;
        final AppEntry app;
        final String fieldValue;
        final Field.Function function;

        Item(String label, Field.Function function) {
            this.label = label;
            this.function = function;
            fieldValue = function.name();
            icon = null;
            app = null;
        }

        Item(AppEntry app) {
            this.app = app;
            label = app.label;
            icon = app.icon;
            function = null;
            fieldValue = app.component.flattenToString();
        }
    }

    /** @param missing Name der nicht gefundenen Funktion für die Überschrift oder null. */
    public static Intent pickFor(Context context, Field field, String missing) {
        return new Intent(context, AppsActivity.class)
                .putExtra(EXTRA_FIELD, field.name())
                .putExtra(EXTRA_MISSING, missing);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        String field = getIntent().getStringExtra(EXTRA_FIELD);
        pickField = field == null ? null : Field.valueOf(field);
        setContentView(R.layout.activity_apps);
        findViewById(R.id.back).setVisibility(isPicking() ? View.VISIBLE : View.GONE);
        page = savedInstanceState == null ? 0 : savedInstanceState.getInt(STATE_PAGE);
        String missing = getIntent().getStringExtra(EXTRA_MISSING);
        ((TextView) findViewById(R.id.title)).setText(missing != null
                ? getString(R.string.pick_missing, missing)
                : getString(pickField == null ? R.string.apps : R.string.pick_title));
        findViewById(R.id.previous).setOnClickListener(v -> pager.turnBy(-1));
        findViewById(R.id.next).setOnClickListener(v -> pager.turnBy(1));
        columns = Math.max(4, getResources().getConfiguration().screenWidthDp / MIN_TILE_DP);
        pager = findViewById(R.id.pager);
        pager.setUp(createGrid(), createGrid(), new PagerView.Pages() {
            @Override
            public void bind(View view, int page) {
                bindGrid(view, page);
            }

            @Override
            public void onPageChanged(int page, int count) {
                showPosition(page, count);
            }
        });
    }

    @Override
    protected int railItem() {
        return isPicking() ? R.id.rail_settings : R.id.rail_apps;
    }

    @Override
    protected boolean isPicking() {
        return pickField != null;
    }

    @Override
    protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        state.putInt(STATE_PAGE, page);
    }

    /** Lädt bei jeder Rückkehr neu, damit (de)installierte Apps ohne Hintergrunddienst auffallen. */
    @Override
    protected void onResume() {
        super.onResume();
        Context app = getApplicationContext();
        int iconSize = getResources().getDimensionPixelSize(R.dimen.app_icon);
        Background.run(() -> AppRepository.load(app, iconSize), this::show);
    }

    private int tilesPerPage() {
        return ROWS * columns;
    }

    /** Eine leere Seite, ihre Kacheln stehen der Reihe nach im Tag. */
    private View createGrid() {
        LinearLayout grid = new LinearLayout(this);
        grid.setOrientation(LinearLayout.VERTICAL);
        int side = getResources().getDimensionPixelSize(R.dimen.screen_padding);
        grid.setPadding(side, 0, side, 0);
        View[] tiles = new View[tilesPerPage()];
        int gap = getResources().getDimensionPixelSize(R.dimen.gap);
        LayoutInflater inflater = LayoutInflater.from(this);
        for (int row = 0; row < ROWS; row++) {
            LinearLayout line = new LinearLayout(this);
            LinearLayout.LayoutParams lineParams = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, 0, 1);
            lineParams.topMargin = row == 0 ? 0 : gap;
            grid.addView(line, lineParams);
            for (int column = 0; column < columns; column++) {
                View tile = inflater.inflate(R.layout.item_app, line, false);
                LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                        0, ViewGroup.LayoutParams.MATCH_PARENT, 1);
                params.leftMargin = column == 0 ? 0 : gap;
                applyLook(tile);
                line.addView(tile, params);
                tiles[row * columns + column] = tile;
            }
        }
        grid.setTag(tiles);
        return grid;
    }

    private void show(List<AppEntry> apps) {
        items.clear();
        if (pickField != null) {
            for (Field.Function function : Field.Function.values()) {
                items.add(new Item(getString(function.title), function));
            }
        }
        for (AppEntry app : apps) {
            items.add(new Item(app));
        }
        if (pickField == null) {
            addOwn(Field.Function.SOUND);
            addOwn(Field.Function.FUEL);
            addOwn(Field.Function.ROADS);
            addOwn(Field.Function.STOPWATCH);
        }
        pager.show(page, Math.max(1, (items.size() + tilesPerPage() - 1) / tilesPerPage()));
    }

    private static Class<? extends BaseActivity> pageOf(Field.Function function) {
        switch (function) {
            case FUEL:
                return FuelActivity.class;
            case ROADS:
                return RoadsActivity.class;
            case STOPWATCH:
                return StopwatchActivity.class;
            default:
                return SoundActivity.class;
        }
    }

    /** Reiht eine eigene Seite nach dem Alphabet zwischen die Apps ein. */
    private void addOwn(Field.Function function) {
        Item own = new Item(getString(function.title), function);
        Collator collator = Collator.getInstance();
        int at = 0;
        while (at < items.size() && collator.compare(items.get(at).label, own.label) < 0) {
            at++;
        }
        items.add(at, own);
    }

    private void bindGrid(View grid, int page) {
        View[] tiles = (View[]) grid.getTag();
        for (int i = 0; i < tiles.length; i++) {
            int index = page * tiles.length + i;
            bind(tiles[i], index < items.size() ? items.get(index) : null);
        }
    }

    private void showPosition(int page, int pages) {
        this.page = page;
        ((TextView) findViewById(R.id.page_number)).setText(getString(R.string.page_of, page + 1, pages));
        showMarks(pages);
        setArrow(R.id.previous, page > 0);
        setArrow(R.id.next, page < pages - 1);
    }

    /** Ein Strich je Seite, der aktuelle ist hell. */
    private void showMarks(int pages) {
        ViewGroup marks = findViewById(R.id.page_marks);
        marks.removeAllViews();
        for (int i = 0; i < pages; i++) {
            View mark = new View(this);
            mark.setBackgroundResource(R.color.text);
            mark.setAlpha(i == page ? 1 : 0.35f);
            LinearLayout.LayoutParams params =
                    new LinearLayout.LayoutParams(Math.round(dp(24)), Math.round(dp(3)));
            params.leftMargin = params.rightMargin = Math.round(dp(4));
            marks.addView(mark, params);
        }
    }

    private void setArrow(int id, boolean enabled) {
        View arrow = findViewById(id);
        arrow.setEnabled(enabled);
        arrow.setAlpha(enabled ? 1 : 0.35f);
    }

    private void bind(View tile, Item item) {
        tile.setVisibility(item == null ? View.INVISIBLE : View.VISIBLE);
        if (item == null) {
            return;
        }
        ((TextView) tile.findViewById(R.id.label)).setText(item.label);
        ImageView icon = tile.findViewById(R.id.icon);
        if (item.function != null) {
            AppIcons.show(icon, item.function.icon);
        } else {
            icon.setImageBitmap(item.icon);
        }
        tile.setOnClickListener(v -> choose(item));
        tile.setOnLongClickListener(item.app == null ? null : v -> {
            Launch.appInfo(this, item.app.component.getPackageName());
            return true;
        });
    }

    private void choose(Item item) {
        if (pickField == null && item.app == null) {
            openPage(pageOf(item.function));
        } else if (pickField == null) {
            Launch.app(this, item.app.component);
        } else {
            pickField.save(this, item.fieldValue);
            finish();
        }
    }
}
