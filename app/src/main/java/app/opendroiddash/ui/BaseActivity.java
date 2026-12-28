package app.opendroiddash.ui;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;

import java.util.Map;

import app.opendroiddash.R;
import app.opendroiddash.apps.AppIcons;
import app.opendroiddash.apps.AppsActivity;
import app.opendroiddash.fields.Field;
import app.opendroiddash.fuel.FuelActivity;
import app.opendroiddash.library.LibraryActivity;
import app.opendroiddash.phone.PhoneActivity;
import app.opendroiddash.radio.FmRadio;
import app.opendroiddash.radio.RadioActivity;
import app.opendroiddash.settings.SettingsActivity;
import app.opendroiddash.sound.SoundActivity;
import app.opendroiddash.sport.StopwatchActivity;
import app.opendroiddash.trips.RoadsActivity;
import app.opendroiddash.trips.TripsActivity;
import app.opendroiddash.util.Background;
import app.opendroiddash.util.Launch;

/** Gemeinsame Grundlage aller Seiten: Skalierung, Farben, Symbolleiste und Belegung der Felder. */
public abstract class BaseActivity extends Activity {
    /** Zuletzt geladene Belegung, damit neue Seiten nicht leer erscheinen. */
    private static Map<Field, Field.Content> fields;
    /** Nach "Start" in der Symbolleiste schließen sich alle Seiten über der Startseite. */
    private static boolean returningToStart;

    private Look look;

    @Override
    protected void attachBaseContext(Context base) {
        super.attachBaseContext(base);
        applyOverrideConfiguration(DesignScale.configuration(base));
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        look = Look.load(this);
        getWindow().setBackgroundDrawableResource(look.black ? R.color.black : R.drawable.bg_studio);
    }

    /** Setzt die Seite neben die Symbolleiste. */
    @Override
    public void setContentView(int layout) {
        View frame = getLayoutInflater().inflate(R.layout.view_frame, null);
        getLayoutInflater().inflate(layout, (ViewGroup) frame.findViewById(R.id.page));
        super.setContentView(frame);
        look.apply(frame);
        setUpRail();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (isStartPage()) {
            returningToStart = false;
        } else if (returningToStart) {
            finish();
            overridePendingTransition(0, 0);
            return;
        }
        if (!look.sameAs(Look.load(this))) {
            recreate(); // Farben wurden auf einer anderen Seite geändert.
            return;
        }
        if (fields != null) {
            showFields(fields);
        }
        Context app = getApplicationContext();
        int iconSize = getResources().getDimensionPixelSize(R.dimen.app_icon);
        Background.run(() -> Field.loadAll(app, iconSize), loaded -> {
            fields = loaded;
            if (!isDestroyed()) {
                showFields(loaded);
            }
        });
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus && !isInSplitScreen()
                && DesignScale.statusBarFound(this, findViewById(android.R.id.content).getHeight())) {
            recreate();
        }
    }

    private boolean isInSplitScreen() {
        return Build.VERSION.SDK_INT >= 24 && isInMultiWindowMode();
    }

    /** Eintrag der Symbolleiste, zu dem die Seite gehört. */
    protected int railItem() {
        return R.id.rail_settings;
    }

    /** true, wenn die App-Übersicht gerade ein Feld belegt statt Apps zu starten. */
    protected boolean isPicking() {
        return false;
    }

    /** Wird bei jeder Rückkehr aufgerufen, überschreibende Seiten müssen super aufrufen. */
    protected void showFields(Map<Field, Field.Content> contents) {
        bindRailField(R.id.rail_navigation, Field.NAVIGATION, contents);
        bindRailField(R.id.rail_phone, Field.PHONE, contents);
    }

    /** Legt eine Fläche hinter alles. */
    protected final void addBackdrop(View view) {
        ((ViewGroup) getWindow().getDecorView()).addView(view, 0, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
    }

    /** Blendet das Umgebungslicht in der Akzentfarbe ein oder aus. */
    protected final void showAmbient(boolean visible) {
        findViewById(R.id.frame_ambient).animate().alpha(visible ? 1 : 0).setDuration(600);
    }

    /** Lässt eine Ansicht über ihren eigenen Rand hinaus zeichnen. */
    protected static void allowOverflow(View view) {
        while (view.getParent() instanceof ViewGroup) {
            view = (View) view.getParent();
            ((ViewGroup) view).setClipChildren(false);
            ((ViewGroup) view).setClipToPadding(false);
        }
    }

    protected final Look look() {
        return look;
    }

    /** Für nachträglich eingefügte Views, einmal je View. */
    protected final void applyLook(View view) {
        look.apply(view);
    }

    protected final float dp(float value) {
        return value * getResources().getDisplayMetrics().density;
    }

    protected final void openField(Field field, Field.Content content) {
        if (content.function == Field.Function.APPS) {
            openPage(AppsActivity.class);
        } else if (content.function == Field.Function.TRIPS) {
            openPage(TripsActivity.class);
        } else if (content.function == Field.Function.MUSIC) {
            openPage(LibraryActivity.class);
        } else if (content.function == Field.Function.FUEL) {
            openPage(FuelActivity.class);
        } else if (content.function == Field.Function.SOUND) {
            openPage(SoundActivity.class);
        } else if (content.function == Field.Function.ROADS) {
            openPage(RoadsActivity.class);
        } else if (content.function == Field.Function.STOPWATCH) {
            openPage(StopwatchActivity.class);
        } else if (content.app != null && FmRadio.PACKAGE.equals(content.app.getPackageName())) {
            openPage(RadioActivity.class);
        } else if (content.app != null && PhoneActivity.replaces(this, content.app)) {
            openPage(PhoneActivity.class);
        } else if (content.app != null) {
            Launch.app(this, content.app);
        } else {
            startActivity(AppsActivity.pickFor(this, field, content.title));
        }
    }

    protected static void setIcon(ImageView view, Field.Content content) {
        if (content.iconRes != 0) {
            AppIcons.show(view, content.iconRes);
        } else {
            view.setImageBitmap(content.icon);
        }
    }

    private boolean isStartPage() {
        return railItem() == R.id.rail_home;
    }

    private void setUpRail() {
        setUpRailItem(R.id.rail_home, R.drawable.ic_home, R.string.start_page, v -> {
            if (!isStartPage()) {
                returningToStart = true;
                finish();
                overridePendingTransition(0, 0);
            }
        });
        setUpRailItem(R.id.rail_navigation, R.drawable.app_navigation, R.string.navigation, null);
        setUpRailItem(R.id.rail_phone, R.drawable.app_phone, R.string.phone, null);
        setUpRailItem(R.id.rail_apps, R.drawable.ic_apps, R.string.apps,
                v -> openPage(AppsActivity.class));
        setUpRailItem(R.id.rail_settings, R.drawable.ic_settings, R.string.settings,
                v -> openPage(SettingsActivity.class));
        View back = findViewById(R.id.back);
        if (back != null) {
            back.setOnClickListener(v -> finish());
        }
    }

    private void setUpRailItem(int id, int icon, int name, View.OnClickListener listener) {
        View item = findViewById(id);
        item.setContentDescription(getString(name));
        AppIcons.show(item.findViewById(R.id.rail_icon), icon);
        item.findViewById(R.id.rail_active)
                .setVisibility(id == railItem() ? View.VISIBLE : View.INVISIBLE);
        if (listener != null) {
            item.setOnClickListener(listener);
        }
    }

    private void bindRailField(int id, Field field, Map<Field, Field.Content> contents) {
        Field.Content content = contents.get(field);
        View item = findViewById(id);
        item.setContentDescription(content.title);
        ImageView icon = item.findViewById(R.id.rail_icon);
        setIcon(icon, content);
        icon.setAlpha(content.isMissing() ? 0.4f : 1);
        item.setOnClickListener(v -> openField(field, content));
    }

    protected final void openPage(Class<? extends BaseActivity> page) {
        if (getClass() == page && !isPicking()) {
            return;
        }
        startActivity(new Intent(this, page)
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP));
        if (!isStartPage()) {
            finish();
        }
        overridePendingTransition(0, 0);
    }
}
