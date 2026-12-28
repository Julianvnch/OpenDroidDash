package app.opendroiddash.radio;

import android.Manifest;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.List;

import app.opendroiddash.R;
import app.opendroiddash.ui.TileDrawable;
import app.opendroiddash.util.Background;
import app.opendroiddash.util.Launch;

/** Ordnet einem Sender ein Logo zu oder löscht ihn. Jede Wahl gilt sofort. */
public final class LogoActivity extends RadioPage {
    private static final String EXTRA_KHZ = "khz";
    private static final int COLUMNS = 3;
    private static final int REQUEST_STORAGE = 1;

    private Station station;
    private ViewGroup rows;
    private LinearLayout row;
    private int count;
    private boolean rationaleBefore;

    static Intent edit(Context context, int khz) {
        return new Intent(context, LogoActivity.class).putExtra(EXTRA_KHZ, khz);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setUp(R.layout.activity_radio_logo, R.string.radio_choose_logo);
        int khz = getIntent().getIntExtra(EXTRA_KHZ, 0);
        Station saved = Stations.at(Stations.load(this), khz);
        station = saved == null ? Station.suggested(khz) : saved;
        rows = findViewById(R.id.logo_rows);
        TileDrawable.setActive(findViewById(R.id.logo_done), true);
        findViewById(R.id.logo_done).setOnClickListener(v -> {
            Stations.put(this, station);
            finish();
        });
        findViewById(R.id.logo_delete).setOnClickListener(v -> {
            Stations.remove(this, khz);
            finish();
        });
        showLogos();
    }

    private void choose(Station chosen) {
        station = chosen;
        Stations.put(this, station);
        showLogos();
    }

    private void showLogos() {
        showStation();
        clear();
        for (Logo logo : Logo.all()) {
            addLogo(new Station(station.khz, logo.title));
        }
        for (String file : OwnLogos.imported(this)) {
            addLogo(Station.withFile(station.khz, file));
        }
        addLogo(new Station(station.khz, ""));
        View own = addTile(getString(R.string.radio_choose_own));
        ((ImageView) own.findViewById(R.id.choice_icon)).setImageResource(R.drawable.ic_plus);
        own.setOnClickListener(v -> chooseOwn());
        fillRow();
    }

    private void showStation() {
        ((LogoView) findViewById(R.id.radio_logo)).show(station, look().accent);
        ((TextView) findViewById(R.id.radio_name)).setText(
                station.name().isEmpty() ? getString(R.string.radio) : station.name());
        ((TextView) findViewById(R.id.radio_mhz)).setText(
                getString(R.string.mhz_value, Frequency.text(station.khz)));
        showLight(RadioStyle.LIST, LogoImages.color(this, station, look().accent));
    }

    private void addLogo(Station choice) {
        View tile = addTile(choice.name().isEmpty() ? getString(R.string.radio_no_logo) : choice.name());
        ((LogoView) tile.findViewById(R.id.choice_logo)).show(choice, look().accent);
        TileDrawable.setSelected(tile, choice.equals(station));
        tile.setOnClickListener(v -> choose(choice));
    }

    private void clear() {
        rows.removeAllViews();
        count = 0;
        show(findViewById(R.id.logo_hint), false);
    }

    private View addTile(String name) {
        int gap = Math.round(dp(12));
        int column = count % COLUMNS;
        if (column == 0) {
            row = new LinearLayout(this);
            LinearLayout.LayoutParams size = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            size.topMargin = count == 0 ? 0 : gap;
            rows.addView(row, size);
        }
        View tile = getLayoutInflater().inflate(R.layout.radio_logo_tile, row, false);
        applyLook(tile);
        ((LinearLayout.LayoutParams) tile.getLayoutParams()).setMarginStart(column == 0 ? 0 : gap);
        ((TextView) tile.findViewById(R.id.choice_name)).setText(name);
        row.addView(tile);
        count++;
        return tile;
    }

    /** Unsichtbare Tasten halten die letzte Reihe im Raster. */
    private void fillRow() {
        while (count % COLUMNS != 0) {
            addTile("").setVisibility(View.INVISIBLE);
        }
    }

    private void chooseOwn() {
        if (Build.VERSION.SDK_INT >= 23 && checkSelfPermission(Manifest.permission.READ_EXTERNAL_STORAGE)
                != PackageManager.PERMISSION_GRANTED) {
            rationaleBefore = shouldShowRequestPermissionRationale(Manifest.permission.READ_EXTERNAL_STORAGE);
            requestPermissions(new String[]{Manifest.permission.READ_EXTERNAL_STORAGE}, REQUEST_STORAGE);
            return;
        }
        Context app = getApplicationContext();
        Background.run(() -> OwnLogos.find(app), found -> {
            if (!isDestroyed()) {
                showFound(found);
            }
        });
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] results) {
        if (requestCode != REQUEST_STORAGE || results.length == 0) {
            return;
        }
        if (results[0] == PackageManager.PERMISSION_GRANTED) {
            chooseOwn();
        } else if (Build.VERSION.SDK_INT >= 23 && !rationaleBefore
                && !shouldShowRequestPermissionRationale(Manifest.permission.READ_EXTERNAL_STORAGE)) {
            // Android fragt nicht mehr: Die Freigabe geht nur noch über die App-Info.
            Launch.appInfo(this, getPackageName());
        }
    }

    private void showFound(List<OwnLogos.Found> found) {
        clear();
        View back = addTile(getString(R.string.radio_back_to_logos));
        ((ImageView) back.findViewById(R.id.choice_icon)).setImageResource(R.drawable.ic_back);
        back.setOnClickListener(v -> showLogos());
        for (OwnLogos.Found image : found) {
            View tile = addTile(image.name);
            ImageView icon = tile.findViewById(R.id.choice_icon);
            icon.setScaleType(ImageView.ScaleType.FIT_CENTER);
            icon.setImageBitmap(image.thumb);
            tile.setOnClickListener(v -> take(image));
        }
        fillRow();
        show(findViewById(R.id.logo_hint), found.isEmpty());
    }

    private void take(OwnLogos.Found image) {
        Context app = getApplicationContext();
        Background.run(() -> OwnLogos.copy(app, image), file -> {
            if (file == null || isDestroyed()) {
                return;
            }
            Station chosen = Station.withFile(station.khz, file);
            LogoImages.forget(chosen.image);
            choose(chosen);
        });
    }
}
