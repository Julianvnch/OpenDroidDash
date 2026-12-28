package app.opendroiddash.map;

import android.view.View;
import android.widget.TextView;

import java.text.NumberFormat;

import app.opendroiddash.R;
import app.opendroiddash.ui.SwitchView;
import app.opendroiddash.ui.TileDrawable;
import app.opendroiddash.util.Words;

/** Reiter „Karte“ der Einstellungen. Jede Änderung ist sofort in der Vorschau zu sehen. */
public final class MapSection {
    private final View section;
    private final LiveMapView preview;
    private final MapSettings settings;
    private final int accent;

    public MapSection(View section, int accent) {
        this.section = section;
        this.accent = accent;
        settings = new MapSettings(section.getContext());
        preview = section.findViewById(R.id.map_preview);
        preview.setPreview();
        preview.setAccent(accent);
        TileDrawable.setActiveFrame(section.findViewById(R.id.map_frame), false);
        ((TextView) section.findViewById(R.id.map_heading)).setText(R.string.map_heading);
        ((TextView) section.findViewById(R.id.map_north)).setText(R.string.map_north);
        on(R.id.map_wider, () -> settings.step(1));
        on(R.id.map_closer, () -> settings.step(-1));
        on(R.id.map_heading, () -> settings.north = false);
        on(R.id.map_north, () -> settings.north = true);
        on(R.id.map_tempo, () -> settings.tempo = !settings.tempo);
        on(R.id.map_bright, () -> settings.bright = !settings.bright);
        showValues();
    }

    /** Die Vorschau belegt nur Speicher, solange sie zu sehen ist. */
    public void setVisible(boolean visible) {
        preview.setActive(visible);
    }

    private void on(int id, Runnable change) {
        section.findViewById(id).setOnClickListener(v -> {
            change.run();
            settings.save();
            showValues();
            preview.show(settings);
        });
    }

    private void showValues() {
        ((TextView) section.findViewById(R.id.map_area)).setText(section.getContext().getString(R.string.map_kilometers,
                NumberFormat.getInstance(Words.locale()).format(settings.kilometers())));
        enable(R.id.map_wider, settings.canStep(1));
        enable(R.id.map_closer, settings.canStep(-1));
        TileDrawable.setActive(section.findViewById(R.id.map_heading), !settings.north);
        TileDrawable.setActive(section.findViewById(R.id.map_north), settings.north);
        toggle(R.id.map_tempo, R.id.map_tempo_state, settings.tempo);
        toggle(R.id.map_bright, R.id.map_bright_state, settings.bright);
    }

    private void enable(int id, boolean enabled) {
        View button = section.findViewById(id);
        button.setEnabled(enabled);
        button.setAlpha(enabled ? 1 : 0.35f);
    }

    private void toggle(int id, int state, boolean on) {
        section.findViewById(id).setSelected(on);
        ((SwitchView) section.findViewById(state)).show(on, accent);
    }
}
