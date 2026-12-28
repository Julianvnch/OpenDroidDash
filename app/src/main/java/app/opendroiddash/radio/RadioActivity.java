package app.opendroiddash.radio;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

import app.opendroiddash.R;
import app.opendroiddash.ui.Fonts;
import app.opendroiddash.ui.TileDrawable;
import app.opendroiddash.util.Background;
import app.opendroiddash.util.Launch;

/** UKW-Radio in einer von sechs Ansichten. Spielt weiter, wenn die Seite zugeht. */
public final class RadioActivity extends RadioPage
        implements DialView.Listener, FmRadio.Listener, TileDrag.Listener {
    private static final ComponentName ORIGINAL =
            new ComponentName(FmRadio.PACKAGE, FmRadio.PACKAGE + ".RadioMain");
    private static final long POLL_MS = 300;
    /** Erst wenn der Knopf so lange ruht, wird umgeschaltet. */
    private static final long KNOB_REST_MS = 250;
    private static final int COLUMNS = 2;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable tuneByKnob = this::tuneByKnob;
    private final List<View> tiles = new ArrayList<>();
    private final TileDrag drag = new TileDrag(tiles, this);
    private FmRadio radio;
    private RadioStyle style;
    private ViewGroup content;
    private DialView dial;
    private List<Station> stations;
    /** Frequenz unter dem Finger oder 0. */
    private int preview;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setUp(R.layout.activity_radio, R.string.radio);
        radio = FmRadio.get(this);
        content = findViewById(R.id.radio_content);
        View styles = findViewById(R.id.radio_styles);
        show(styles, true);
        styles.setOnClickListener(v -> startActivity(new Intent(this, StylesActivity.class)));
        findViewById(R.id.radio_save).setOnClickListener(v -> save());
        if (savedInstanceState == null) {
            radio.turnOn();
        }
    }

    @Override
    protected void onStart() {
        super.onStart();
        stations = Stations.load(this);
        RadioStyle chosen = RadioStyle.load(this);
        if (chosen != style) {
            style = chosen;
            Context app = getApplicationContext();
            List<Station> needed = Stations.including(stations, radio.frequency());
            Background.run(() -> {
                LogoImages.preload(app, needed);
                return chosen;
            }, ready -> {
                if (!isDestroyed() && ready == style) {
                    build();
                }
            });
        }
        radio.addListener(this, POLL_MS);
        onRadio();
    }

    @Override
    protected void onStop() {
        super.onStop();
        radio.removeListener(this);
        handler.removeCallbacks(tuneByKnob);
        preview = 0;
    }

    /** Setzt die gewählte Ansicht ein. Welche Teile es gibt, bestimmt ihr Layout. */
    private void build() {
        content.removeAllViews();
        tiles.clear();
        View view = getLayoutInflater().inflate(style.layout, content, false);
        applyLook(view);
        content.addView(view);
        dial = content.findViewById(R.id.radio_dial);
        if (dial != null) {
            dial.setUp(look().accent, this);
        }
        TextView number = content.findViewById(R.id.radio_number);
        if (number != null) {
            number.setTypeface(Fonts.light(this));
        }
        content.findViewById(R.id.radio_status).setOnClickListener(v -> {
            if (radio.state() == FmRadio.State.FAILED) {
                Launch.app(this, ORIGINAL);
            } else {
                radio.turnOn();
            }
        });
        View power = content.findViewById(R.id.radio_power);
        View logo = content.findViewById(R.id.radio_logo);
        if (logo != null) {
            logo.setOnLongClickListener(v -> {
                editCurrent();
                return true;
            });
        }
        (power == null ? logo : power).setOnClickListener(v -> switchPower());
        setUpSkip(R.id.radio_previous, false);
        setUpSkip(R.id.radio_next, true);
        View next = content.findViewById(R.id.radio_next);
        if (next instanceof KnobView) {
            ((KnobView) next).setOnTurn(this::turn);
        }
        ViewGroup rows = content.findViewById(R.id.radio_tiles);
        if (rows != null) {
            addTiles(rows);
        }
        onRadio();
    }

    private void setUpSkip(int id, boolean up) {
        View button = content.findViewById(id);
        if (button != null) {
            button.setOnClickListener(v -> radio.skip(up));
            button.setOnLongClickListener(v -> {
                radio.seek(up);
                return true;
            });
        }
    }

    private void addTiles(ViewGroup rows) {
        int gap = Math.round(dp(12));
        LinearLayout row = null;
        for (int i = 0; i < Stations.MAX; i++) {
            if (i % COLUMNS == 0) {
                row = new LinearLayout(this);
                LinearLayout.LayoutParams size =
                        new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1);
                size.topMargin = i == 0 ? 0 : gap;
                rows.addView(row, size);
            }
            View tile = getLayoutInflater().inflate(R.layout.radio_tile, row, false);
            applyLook(tile);
            ((LinearLayout.LayoutParams) tile.getLayoutParams()).setMarginStart(i % COLUMNS == 0 ? 0 : gap);
            row.addView(tile);
            row.setClipChildren(false);
            tile.setOnTouchListener(drag);
            tiles.add(tile);
        }
    }

    private void switchPower() {
        if (isActive()) {
            radio.turnOff();
        } else {
            radio.turnOn();
        }
    }

    private boolean isActive() {
        return radio.state() == FmRadio.State.ON || radio.state() == FmRadio.State.CONNECTING;
    }

    private void turn(int clicks) {
        if (radio.state() != FmRadio.State.ON || !Frequency.isFm(radio.frequency())) {
            return;
        }
        int khz = preview == 0 ? radio.frequency() : preview;
        for (int i = 0; i < Math.abs(clicks); i++) {
            khz = Frequency.step(khz, clicks > 0);
        }
        onPreview(khz);
        ((GlassScaleView) dial).preview(khz);
        handler.removeCallbacks(tuneByKnob);
        handler.postDelayed(tuneByKnob, KNOB_REST_MS);
    }

    private void tuneByKnob() {
        onTune(preview);
    }

    @Override
    public void onPreview(int khz) {
        preview = khz;
        onRadio();
    }

    /** Ist das Radio aus, schaltet ein Tipp auf einen Sender es nicht ungefragt ein. */
    @Override
    public void onTune(int khz) {
        preview = 0;
        radio.tune(khz);
        onRadio();
    }

    @Override
    public void onEdit(Station station) {
        startActivity(LogoActivity.edit(this, station.khz));
    }

    /** Beim Loslassen stehen die Tasten schon so da, hier wird es gespeichert. */
    @Override
    public void onMoved(int from, int to) {
        Stations.move(this, from, to);
        stations = Stations.load(this);
        onRadio();
    }

    @Override
    public void onHeld(int index) {
        onEdit(stations.get(index));
    }

    private void editCurrent() {
        if (Frequency.isFm(radio.frequency())
                && (Stations.at(stations, radio.frequency()) != null || stations.size() < Stations.MAX)) {
            startActivity(LogoActivity.edit(this, radio.frequency()));
        }
    }

    /** Speichert sofort mit dem passenden Logo; auf der nächsten Seite lässt es sich ändern. */
    private void save() {
        Stations.put(this, Station.suggested(radio.frequency()));
        startActivity(LogoActivity.edit(this, radio.frequency()));
    }

    @Override
    public void onRadio() {
        int khz = preview == 0 ? radio.frequency() : preview;
        boolean fm = Frequency.isFm(khz);
        boolean on = radio.state() == FmRadio.State.ON;
        Station saved = Stations.at(stations, khz);
        Station station = !fm ? null : saved == null ? Station.suggested(khz) : saved;
        boolean canSave = on && fm && saved == null && preview == 0 && !radio.isSeeking()
                && stations.size() < Stations.MAX;
        show(findViewById(R.id.radio_save), canSave && tiles.isEmpty());
        int color = station == null ? look().accent : LogoImages.color(this, station, look().accent);
        showLight(style, on ? color : 0);
        if (content.getChildCount() == 0) {
            return; // Die Logos laden noch.
        }
        showTexts(station, khz, on);
        LogoView logo = content.findViewById(R.id.radio_logo);
        if (logo != null) {
            logo.show(station, look().accent);
            logo.setAlpha(on ? 1 : 0.45f);
        }
        if (dial != null) {
            // Beim Ziehen bestimmt der Finger die Stellung, nicht das Radio.
            if (preview == 0) {
                dial.show(dial instanceof StageView ? Stations.including(stations, khz)
                        : Stations.byFrequency(stations), fm ? khz : 0);
            }
            dial.setAlpha(on ? 1 : 0.45f);
            dial.setEnabled(on);
            if (dial instanceof GlassScaleView) {
                ((GlassScaleView) dial).setGlow(on ? color : 0);
            }
        }
        View power = content.findViewById(R.id.radio_power);
        if (power != null) {
            power.setActivated(isActive());
            power.setContentDescription(getString(isActive() ? R.string.radio_turn_off : R.string.radio_turn_on));
        }
        for (int id : new int[]{R.id.radio_previous, R.id.radio_next}) {
            View button = content.findViewById(id);
            if (button != null) {
                button.setEnabled(on);
                button.setAlpha(on ? 1 : 0.4f);
            }
        }
        showTiles(khz, on, canSave);
    }

    private void showTexts(Station station, int khz, boolean on) {
        String number = station != null ? Frequency.text(khz) : khz == 0 ? "--" : String.valueOf(khz);
        String unit = khz == 0 ? "" : station != null ? getString(R.string.mhz_value, number)
                : getString(R.string.khz_value, khz);
        boolean busy = !on || radio.isSeeking() && preview == 0;
        String name = station == null ? "" : station.name();
        setText(R.id.radio_name, name.isEmpty() ? getString(R.string.radio) : name, true);
        setText(R.id.radio_number, number, true);
        // Diese Zeilen teilen sich den Platz mit dem Zustand.
        setText(R.id.radio_mhz, unit, !busy);
        setText(R.id.radio_line, name.isEmpty() ? unit : getString(R.string.radio_line, name, number), !busy);
        FmRadio.State state = radio.state();
        boolean tapLogo = content.findViewById(R.id.radio_power) == null;
        setText(R.id.radio_status, getString(state == FmRadio.State.CONNECTING ? R.string.radio_connecting
                : state == FmRadio.State.FAILED ? R.string.radio_failed
                : state == FmRadio.State.ON ? R.string.radio_seeking
                : tapLogo ? R.string.radio_off_tap : R.string.radio_off), busy);
    }

    private void setText(int id, String text, boolean visible) {
        TextView view = content.findViewById(id);
        if (view != null) {
            view.setText(text);
            show(view, visible);
        }
    }

    private void showTiles(int khz, boolean on, boolean canSave) {
        drag.setCount(stations.size());
        for (int i = 0; i < tiles.size(); i++) {
            View tile = tiles.get(i);
            Station station = i < stations.size() ? stations.get(i) : null;
            boolean saveHere = i == stations.size();
            int index = i;
            tile.setVisibility(station != null || saveHere ? View.VISIBLE : View.INVISIBLE);
            LogoView logo = tile.findViewById(R.id.tile_logo);
            TextView text = tile.findViewById(R.id.tile_text);
            boolean current = station != null && station.khz == khz;
            boolean logoShown = station != null && !station.image.isEmpty();
            show(logo, logoShown);
            logo.show(station, look().accent);
            text.setText(station == null ? "+  " + getString(R.string.radio_save_short)
                    : Frequency.text(station.khz));
            text.setTextColor(getColorOf(current ? R.color.text : R.color.text_secondary));
            TileDrawable.setSelected(tile, current && on);
            tile.setAlpha(station == null ? canSave ? 1 : 0.4f : on ? 1 : 0.5f);
            tile.setEnabled(station == null ? canSave : on);
            tile.setOnClickListener(v -> {
                if (station == null) {
                    save();
                } else {
                    radio.tune(station.khz);
                }
            });
            tile.setOnLongClickListener(station == null ? null : v -> {
                drag.lift(index);
                return true;
            });
        }
    }

    @SuppressWarnings("deprecation") // Der Ersatz existiert erst ab API 23.
    private int getColorOf(int id) {
        return getResources().getColor(id);
    }
}
