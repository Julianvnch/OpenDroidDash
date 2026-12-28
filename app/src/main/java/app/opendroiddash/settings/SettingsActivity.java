package app.opendroiddash.settings;

import android.content.Intent;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import java.util.Map;

import app.opendroiddash.Personal;
import app.opendroiddash.R;
import app.opendroiddash.apps.AppIcons;
import app.opendroiddash.apps.AppsActivity;
import app.opendroiddash.backup.BackupActivity;
import app.opendroiddash.car.CarSection;
import app.opendroiddash.diagnostics.DiagnosticsActivity;
import app.opendroiddash.fields.Field;
import app.opendroiddash.home.HomeActivity;
import app.opendroiddash.map.MapSection;
import app.opendroiddash.media.MediaAccess;
import app.opendroiddash.street.Streets;
import app.opendroiddash.ui.BaseActivity;
import app.opendroiddash.ui.Look;
import app.opendroiddash.ui.TileDrawable;
import app.opendroiddash.util.Launch;

/** Einstellungen von OpenDroidDash: Darstellung, Mein Auto, Karte, Felder, System. */
public final class SettingsActivity extends BaseActivity {
    private static final String STATE_SECTION = "section";

    private static final int[] TABS = {R.id.tab_look, R.id.tab_car, R.id.tab_map, R.id.tab_fields, R.id.tab_system};
    private static final int[] SECTIONS = {R.id.section_look, R.id.section_car, R.id.section_map,
            R.id.section_fields, R.id.section_system};
    private static final int MAP = 2;

    private int section;
    private CarSection car;
    private MapSection map;
    private boolean resumed;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_settings);
        int[] titles = {R.string.look, R.string.car, R.string.map, R.string.fields, R.string.system};
        for (int i = 0; i < TABS.length; i++) {
            int index = i;
            View tab = findViewById(TABS[i]);
            ((TextView) tab).setText(titles[i] == R.string.car
                    ? Personal.text(this, R.string.personal_car_name, R.string.car) : getString(titles[i]));
            tab.setOnClickListener(v -> select(index));
        }
        createSwatches();
        car = new CarSection(findViewById(R.id.section_car), look().black, this::applyLook);
        map = new MapSection(this, findViewById(R.id.section_map), look().accent);
        background(R.id.background_studio, R.string.studio, R.drawable.preview_studio, false);
        background(R.id.background_black, R.string.black, R.drawable.preview_black, true);
        ((TextView) findViewById(R.id.map_source))
                .setText(Streets.source(this));
        row(R.id.row_backup, R.string.backup_row, R.drawable.app_files,
                v -> startActivity(new Intent(this, BackupActivity.class)));
        row(R.id.row_android, R.string.android_settings, R.drawable.app_settings,
                v -> Launch.systemSettings(this));
        row(R.id.row_diagnostics, R.string.diagnostics, R.drawable.app_info,
                v -> startActivity(new Intent(this, DiagnosticsActivity.class)));
        row(R.id.row_launcher, R.string.switch_launcher, R.drawable.app_home,
                v -> startActivity(new Intent(this, HomeActivity.class)));
        row(R.id.row_media, R.string.media_off, R.drawable.app_music,
                v -> Launch.start(this, new Intent("android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS")));
        select(savedInstanceState == null ? 0 : savedInstanceState.getInt(STATE_SECTION));
    }

    @Override
    protected void onResume() {
        super.onResume();
        car.show();
        resumed = true;
        map.setVisible(section == MAP);
        ((TextView) findViewById(R.id.row_media).findViewById(R.id.row_title))
                .setText(MediaAccess.isAllowed(this) ? R.string.media_on : R.string.media_off);
    }

    @Override
    protected void onPause() {
        resumed = false;
        map.setVisible(false);
        super.onPause();
    }

    @Override
    public void onRequestPermissionsResult(int request, String[] permissions, int[] results) {
        super.onRequestPermissionsResult(request, permissions, results);
        map.onPermission(request);
    }

    @Override
    protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        state.putInt(STATE_SECTION, section);
    }

    @Override
    protected void showFields(Map<Field, Field.Content> contents) {
        super.showFields(contents);
        slot(R.id.slot_large, R.string.field_large, Field.LARGE, contents);
        slot(R.id.slot_middle, R.string.field_middle, Field.MIDDLE, contents);
        slot(R.id.slot_small, R.string.field_small, Field.SMALL, contents);
        slot(R.id.slot_navigation, R.string.slot_top, Field.NAVIGATION, contents);
        slot(R.id.slot_phone, R.string.slot_bottom, Field.PHONE, contents);
    }

    private void slot(int id, int name, Field field, Map<Field, Field.Content> contents) {
        Field.Content content = contents.get(field);
        View slot = findViewById(id);
        ((TextView) slot.findViewById(R.id.slot_name)).setText(name);
        ((TextView) slot.findViewById(R.id.slot_title)).setText(content.title);
        setIcon(slot.findViewById(R.id.slot_icon), content);
        slot.setOnClickListener(v -> startActivity(AppsActivity.pickFor(this, field, null)));
    }

    private void select(int index) {
        section = index;
        for (int i = 0; i < TABS.length; i++) {
            boolean selected = i == index;
            View tab = findViewById(TABS[i]);
            TileDrawable.setActive(tab, selected);
            findViewById(SECTIONS[i]).setVisibility(selected ? View.VISIBLE : View.GONE);
        }
        map.setVisible(resumed && index == MAP);
    }

    private void createSwatches() {
        ViewGroup swatches = findViewById(R.id.swatches);
        String[] names = getResources().getStringArray(R.array.accent_names);
        for (int i = 0; i < Look.ACCENTS.length; i++) {
            int color = Look.ACCENTS[i];
            View swatch = getLayoutInflater()
                    .inflate(R.layout.item_swatch, swatches, false);
            applyLook(swatch);
            ((TextView) swatch.findViewById(R.id.swatch_name)).setText(names[i]);
            GradientDrawable dot = new GradientDrawable();
            dot.setShape(GradientDrawable.OVAL);
            dot.setColor(color);
            swatch.findViewById(R.id.swatch_color).setBackground(dot);
            TileDrawable.setActive(swatch, color == look().accent);
            if (i > 0) {
                ((ViewGroup.MarginLayoutParams) swatch.getLayoutParams()).leftMargin =
                        getResources().getDimensionPixelSize(R.dimen.gap);
            }
            swatch.setOnClickListener(v -> {
                Look.setAccent(this, color);
                recreate();
            });
            swatches.addView(swatch);
        }
    }

    private void background(int id, int title, int preview, boolean black) {
        View view = findViewById(id);
        ((TextView) view.findViewById(R.id.background_title)).setText(title);
        ((ImageView) view.findViewById(R.id.background_image)).setImageResource(preview);
        boolean selected = black == look().black;
        View frame = view.findViewById(R.id.background_frame);
        TileDrawable.setActiveFrame(frame, selected);
        view.findViewById(R.id.background_image).setAlpha(selected ? 1 : 0.6f);
        view.setOnClickListener(v -> {
            Look.setBlack(this, black);
            recreate();
        });
    }

    private void row(int id, int title, int icon, View.OnClickListener listener) {
        View row = findViewById(id);
        ((TextView) row.findViewById(R.id.row_title)).setText(title);
        AppIcons.show(row.findViewById(R.id.row_icon), icon);
        row.setOnClickListener(listener);
    }
}
