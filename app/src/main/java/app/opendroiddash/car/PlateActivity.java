package app.opendroiddash.car;

import android.os.Bundle;
import android.view.View;

import app.opendroiddash.R;
import app.opendroiddash.ui.BaseActivity;
import app.opendroiddash.ui.KeyPad;
import app.opendroiddash.ui.TileDrawable;

/** Eingabe des Kennzeichens in drei Teilen: Ort, Buchstaben, Zahl. */
public final class PlateActivity extends BaseActivity {
    private static final String STATE_PLATE = "plate";
    private static final String STATE_PART = "part";

    private Plate plate;
    private int part;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_plate);
        plate = savedInstanceState == null ? MyCar.load(this).plate
                : MyCar.readPlate(this, savedInstanceState.getString(STATE_PLATE, ""));
        part = savedInstanceState == null ? Plate.CITY : savedInstanceState.getInt(STATE_PART);
        PlateView view = findViewById(R.id.plate);
        view.edit(look().accent, touched -> {
            part = touched;
            show();
        });
        ((KeyPad) findViewById(R.id.keys)).setUp(look(), 8, this::type,
                getResources().getStringArray(R.array.plate_keys));
        View done = findViewById(R.id.done);
        TileDrawable.setActive(done, true);
        done.setOnClickListener(v -> {
            MyCar.save(this, plate);
            finish();
        });
        show();
    }

    @Override
    protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        state.putString(STATE_PLATE, plate.write());
        state.putInt(STATE_PART, part);
    }

    private void type(String key) {
        if (key.equals(KeyPad.BACK)) {
            // Ist ein Teil leer, geht es im vorigen weiter.
            if (plate.part(part).isEmpty() && part > 0) {
                part--;
            }
            plate = plate.shortened(part);
        } else if (key.equals(KeyPad.NEXT)) {
            part = (part + 1) % Plate.PARTS;
        } else {
            if (Character.isDigit(key.charAt(0))) {
                part = Plate.NUMBER;
            }
            plate = plate.typed(part, key);
        }
        show();
    }

    private void show() {
        PlateView view = findViewById(R.id.plate);
        view.show(plate);
        view.mark(part);
        View done = findViewById(R.id.done);
        // Ganz leer heißt: kein eigenes Kennzeichen.
        boolean valid = plate.isComplete() || plate.isEmpty();
        done.setEnabled(valid);
        done.setAlpha(valid ? 1 : 0.4f);
    }
}
