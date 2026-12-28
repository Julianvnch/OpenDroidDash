package app.opendroiddash.sound;

import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import app.opendroiddash.R;
import app.opendroiddash.ui.BaseActivity;
import app.opendroiddash.ui.TileDrawable;

/** Equalizer: Klangkurve zum Ziehen und fertige Klangbilder. */
public final class SoundActivity extends BaseActivity {
    private static final int GAP_DP = 10;

    private Sound sound;
    private CurveView curve;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_sound);
        sound = Sound.get(this);
        curve = findViewById(R.id.curve);
        curve.setUp(look().accent, (gains, done) -> {
            sound.setOwn(gains, done);
            showState();
        });
        createPresets();
        scope(R.id.scope_all, R.string.sound_all, true);
        scope(R.id.scope_music, R.string.sound_music_only, false);
        findViewById(R.id.power).setOnClickListener(v -> {
            sound.setEnabled(!sound.isEnabled());
            show();
        });
        show();
    }

    /** Kein Eintrag der Symbolleiste. */
    @Override
    protected int railItem() {
        return 0;
    }

    @Override
    protected void onResume() {
        super.onResume();
        sound.setListener(this::showState);
        sound.refresh();
        showState();
    }

    @Override
    protected void onPause() {
        super.onPause();
        sound.setListener(null);
    }

    private void createPresets() {
        ViewGroup presets = findViewById(R.id.presets);
        for (Preset preset : Preset.values()) {
            TextView tile = (TextView) getLayoutInflater().inflate(R.layout.item_tab, presets, false);
            tile.setText(preset.title);
            applyLook(tile);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1);
            params.leftMargin = presets.getChildCount() == 0 ? 0 : Math.round(dp(GAP_DP));
            tile.setOnClickListener(v -> {
                sound.choose(preset);
                show();
            });
            presets.addView(tile, params);
        }
    }

    private void scope(int id, int name, boolean everything) {
        TextView tile = findViewById(id);
        tile.setText(name);
        tile.setOnClickListener(v -> {
            sound.setEverything(everything);
            showState();
        });
    }

    private void show() {
        curve.show(sound.gains(), sound.isEnabled());
        showState();
    }

    /** Alles außer der Kurve, sie bewegt beim Ziehen der Finger. */
    private void showState() {
        boolean enabled = sound.isEnabled();
        curve.setActive(enabled);
        ViewGroup presets = findViewById(R.id.presets);
        for (Preset preset : Preset.values()) {
            TileDrawable.setActive(presets.getChildAt(preset.ordinal()), enabled && preset == sound.preset());
        }
        TileDrawable.setActive(findViewById(R.id.scope_all), sound.isEverything());
        TileDrawable.setActive(findViewById(R.id.scope_music), !sound.isEverything());
        View power = findViewById(R.id.power);
        TileDrawable.setActive(power, enabled);
        power.setContentDescription(getString(enabled ? R.string.sound_turn_off : R.string.sound_turn_on));
        ((TextView) findViewById(R.id.state)).setText(sound.hasFailed() ? R.string.sound_failed
                : enabled ? R.string.sound_on : R.string.sound_off);
    }
}
