package app.opendroiddash.car;

import android.content.Context;
import android.content.SharedPreferences;

import app.opendroiddash.Personal;
import app.opendroiddash.R;

/** Form, Lackfarbe und Kennzeichen des Autos auf der Startseite. Ohne eigene Wahl gilt personal.xml. */
final class MyCar {
    private static final String KEY_SHAPE = "shape";
    private static final String KEY_COLOR = "color";
    private static final String KEY_PLATE = "plate";

    final BodyShape shape;
    final BodyColor color;
    final Plate plate;

    private MyCar(BodyShape shape, BodyColor color, Plate plate) {
        this.shape = shape;
        this.color = color;
        this.plate = plate;
    }

    static MyCar load(Context context) {
        SharedPreferences prefs = prefs(context);
        BodyShape shape = Personal.choice(context, R.string.personal_car_shape, BodyShape.values(), BodyShape.MODEL3);
        BodyColor color = Personal.choice(context, R.string.personal_car_color, BodyColor.values(), BodyColor.SILVER);
        for (BodyShape known : BodyShape.values()) {
            shape = known.name().equals(prefs.getString(KEY_SHAPE, "")) ? known : shape;
        }
        for (BodyColor known : BodyColor.values()) {
            color = known.name().equals(prefs.getString(KEY_COLOR, "")) ? known : color;
        }
        String plate = prefs.getString(KEY_PLATE, null);
        return new MyCar(shape, color, readPlate(context,
                plate == null ? context.getString(R.string.personal_plate) : plate));
    }

    /** Nur für Deutschland („D“) gelten dessen Regeln und Plaketten. */
    static Plate readPlate(Context context, String text) {
        return Plate.read(text, context.getString(R.string.personal_plate_country).equals("D"));
    }

    static void save(Context context, BodyShape shape) {
        prefs(context).edit().putString(KEY_SHAPE, shape.name()).apply();
    }

    static void save(Context context, BodyColor color) {
        prefs(context).edit().putString(KEY_COLOR, color.name()).apply();
    }

    static void save(Context context, Plate plate) {
        prefs(context).edit().putString(KEY_PLATE, plate.write()).apply();
    }

    private static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences("car", Context.MODE_PRIVATE);
    }
}
