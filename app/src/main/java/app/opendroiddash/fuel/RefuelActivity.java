package app.opendroiddash.fuel;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;

import java.util.Calendar;

import app.opendroiddash.R;
import app.opendroiddash.trips.TripDistance;
import app.opendroiddash.ui.BaseActivity;
import app.opendroiddash.ui.KeyPad;
import app.opendroiddash.ui.TileDrawable;
import app.opendroiddash.util.Background;
import app.opendroiddash.util.Words;

/** Einen Tankvorgang eintragen oder ändern. */
public final class RefuelActivity extends BaseActivity {
    private static final String EXTRA_TIME = "time";
    private static final String STATE = "state";
    private static final int KM = 0;
    private static final int LITERS = 1;
    private static final int COST = 2;
    private static final int[] ROWS = {R.id.refuel_km, R.id.refuel_liters, R.id.refuel_cost};
    private static final int[] NAMES = {R.string.fuel_km, R.string.refuel_liters, R.string.refuel_cost};
    private static final String[] UNITS = {" km", " l"};
    /** Kilometer ganz, Liter und Euro mit bis zu zwei Stellen hinter dem Komma. */
    private static final String[] VALID = {"[0-9]{0,6}", "[0-9]{0,2}(,[0-9]{0,2})?", "[0-9]{0,3}(,[0-9]{0,2})?"};

    private final String[] texts = {"", "", ""};
    private FuelBook book;
    /** Eintrag, der geändert wird, oder 0. */
    private long edited;
    private long time = System.currentTimeMillis();
    private boolean full = true;
    private int active;
    /** Der Kilometerstand ist aus den Fahrten geschätzt und noch nicht bestätigt. */
    private boolean estimated;
    /** Die nächste Ziffer ersetzt den vorhandenen Wert, statt sich anzuhängen. */
    private boolean replacing;

    static Intent edit(Context context, long time) {
        return new Intent(context, RefuelActivity.class).putExtra(EXTRA_TIME, time);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_refuel);
        edited = getIntent().getLongExtra(EXTRA_TIME, 0);
        for (int i = 0; i < ROWS.length; i++) {
            int index = i;
            findViewById(ROWS[i]).setOnClickListener(v -> activate(index));
        }
        ((KeyPad) findViewById(R.id.keys)).setUp(look(), 10, this::type, "1 2 3", "4 5 6", "7 8 9", Words.comma() + " 0 <");
        findViewById(R.id.day_before).setOnClickListener(v -> moveDay(-1));
        findViewById(R.id.day_after).setOnClickListener(v -> moveDay(1));
        findViewById(R.id.refuel_full).setOnClickListener(v -> {
            full = !full;
            show();
        });
        findViewById(R.id.refuel_save).setOnClickListener(v -> save());
        View delete = findViewById(R.id.refuel_delete);
        delete.setVisibility(edited == 0 ? View.GONE : View.VISIBLE);
        delete.setOnClickListener(v -> ask(true));
        findViewById(R.id.confirm).setOnClickListener(v -> ask(false));
        findViewById(R.id.confirm_no).setOnClickListener(v -> ask(false));
        TileDrawable.setActive(findViewById(R.id.confirm_yes), true);
        findViewById(R.id.confirm_yes).setOnClickListener(v -> {
            book.remove(edited);
            store();
        });
        String[] state = savedInstanceState == null ? null : savedInstanceState.getStringArray(STATE);
        Context app = getApplicationContext();
        Background.run(() -> {
            FuelBook loaded = FuelStore.load(app);
            Refuel last = loaded.last();
            int driven = edited != 0 || last == null ? 0
                    : (int) Math.round(TripDistance.since(app, last.time) / 1000);
            return new Object[]{loaded, driven == 0 ? 0 : last.km + driven};
        }, result -> {
            if (!isDestroyed()) {
                book = (FuelBook) result[0];
                if (state == null) {
                    fill((int) result[1]);
                } else {
                    restore(state);
                }
                show();
            }
        });
    }

    private void fill(int guess) {
        Refuel entry = book.at(edited);
        if (entry != null) {
            time = entry.time;
            full = entry.full;
            texts[KM] = String.valueOf(entry.km);
            texts[LITERS] = decimal(entry.centiliters);
            texts[COST] = decimal(entry.cents);
        } else if (guess > 0) {
            texts[KM] = String.valueOf(guess);
            estimated = true;
        }
        activate(KM);
    }

    private void restore(String[] state) {
        System.arraycopy(state, 0, texts, 0, texts.length);
        active = Integer.parseInt(state[3]);
        time = Long.parseLong(state[4]);
        full = Boolean.parseBoolean(state[5]);
        estimated = Boolean.parseBoolean(state[6]);
    }

    @Override
    protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        if (book != null) {
            state.putStringArray(STATE, new String[]{texts[KM], texts[LITERS], texts[COST], String.valueOf(active),
                    String.valueOf(time), String.valueOf(full), String.valueOf(estimated)});
        }
    }

    @Override
    protected int railItem() {
        return 0;
    }

    private static String decimal(int hundredths) {
        return hundredths / 100 + "," + hundredths / 10 % 10 + hundredths % 10;
    }

    private static int hundredths(String text) {
        String[] parts = (text + ",").split(",", -1);
        String after = (parts[1] + "00").substring(0, 2);
        return (parts[0].isEmpty() ? 0 : Integer.parseInt(parts[0])) * 100 + Integer.parseInt(after);
    }

    private void activate(int index) {
        active = index;
        replacing = true;
        show();
    }

    /** Intern steht immer ein Komma, gezeigt wird das Zeichen der Sprache. */
    private void type(String typed) {
        String key = typed.charAt(0) == Words.comma() ? "," : typed;
        String text = texts[active];
        if (key.equals(KeyPad.BACK)) {
            text = text.isEmpty() ? text : text.substring(0, text.length() - 1);
        } else if (replacing) {
            text = key.equals(",") ? "0," : key;
        } else {
            text += key;
        }
        if (text.matches(VALID[active])) {
            texts[active] = text;
            replacing = false;
            estimated &= active != KM;
            show();
        }
    }

    private void moveDay(int days) {
        Calendar day = Calendar.getInstance();
        day.setTimeInMillis(time);
        day.add(Calendar.DAY_OF_MONTH, days);
        if (day.getTimeInMillis() <= System.currentTimeMillis()) {
            time = day.getTimeInMillis();
            show();
        }
    }

    private void show() {
        if (book == null) {
            return;
        }
        for (int i = 0; i < ROWS.length; i++) {
            View row = findViewById(ROWS[i]);
            TileDrawable.setActive(row, i == active);
            ((TextView) row.findViewById(R.id.refuel_name)).setText(
                    i == KM && estimated ? R.string.refuel_km_estimated : NAMES[i]);
            ((TextView) row.findViewById(R.id.refuel_value)).setText(texts[i].isEmpty() ? "–" : texts[i].replace(',', Words.comma()) + (i == COST ? " " + Words.currency() : UNITS[i]));
        }
        ((TextView) findViewById(R.id.refuel_day)).setText(FuelTexts.day(time));
        boolean today = time + 24 * 3600 * 1000L > System.currentTimeMillis();
        findViewById(R.id.day_after).setEnabled(!today);
        findViewById(R.id.day_after).setAlpha(today ? 0.35f : 1);
        TileDrawable.setSelected(findViewById(R.id.refuel_full), full);
        ((ImageView) findViewById(R.id.refuel_check)).setVisibility(full ? View.VISIBLE : View.INVISIBLE);

        int km = texts[KM].isEmpty() ? 0 : Integer.parseInt(texts[KM]);
        int liters = hundredths(texts[LITERS]);
        int cents = hundredths(texts[COST]);
        boolean fits = km == 0 || book.fits(time, km, edited);
        ((TextView) findViewById(R.id.refuel_hint)).setText(!fits ? getString(R.string.refuel_km_wrong)
                : liters > 0 && cents > 0 ? getString(R.string.refuel_per_liter, FuelTexts.price(cents, liters)) : "");
        View save = findViewById(R.id.refuel_save);
        boolean ready = fits && km > 0 && liters > 0 && cents > 0;
        TileDrawable.setActive(save, ready);
        save.setEnabled(ready);
        save.setAlpha(ready ? 1 : 0.4f);
    }

    private void save() {
        book.remove(edited);
        book.put(new Refuel(time, Integer.parseInt(texts[KM]), hundredths(texts[LITERS]), hundredths(texts[COST]), full));
        store();
    }

    private void store() {
        findViewById(R.id.refuel_save).setEnabled(false);
        Context app = getApplicationContext();
        FuelBook changed = book;
        Background.run(() -> FuelStore.save(app, changed), saved -> {
            if (!isDestroyed()) {
                if (saved) {
                    finish();
                } else {
                    ask(false);
                    ((TextView) findViewById(R.id.refuel_hint)).setText(R.string.save_failed);
                    findViewById(R.id.refuel_save).setEnabled(true);
                }
            }
        });
    }

    private void ask(boolean visible) {
        findViewById(R.id.confirm).setVisibility(visible ? View.VISIBLE : View.GONE);
    }

    @Override
    public void onBackPressed() {
        if (findViewById(R.id.confirm).getVisibility() == View.VISIBLE) {
            ask(false);
        } else {
            super.onBackPressed();
        }
    }
}
