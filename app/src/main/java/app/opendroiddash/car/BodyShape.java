package app.opendroiddash.car;

import app.opendroiddash.R;

/** Wählbare Autos. Das Model 3 kommt aus {@code scripts/model3}, die übrigen Formen zeichnet {@code scripts/CarStudio.java}. */
enum BodyShape {
    MODEL3(R.string.shape_model3, R.drawable.scene_model3_studio, R.drawable.scene_model3_black,
            R.drawable.scene_model3_paint, R.string.scene_model3_plate, R.string.scene_model3_lights),
    CITY(R.string.shape_city, R.drawable.scene_city_studio, R.drawable.scene_city_black, R.drawable.scene_city_paint,
            R.string.scene_city_plate, R.string.scene_city_lights),
    HATCH(R.string.shape_hatch, R.drawable.scene_hatch_studio, R.drawable.scene_hatch_black, R.drawable.scene_hatch_paint,
            R.string.scene_hatch_plate, R.string.scene_hatch_lights),
    SEDAN(R.string.shape_sedan, R.drawable.scene_sedan_studio, R.drawable.scene_sedan_black, R.drawable.scene_sedan_paint,
            R.string.scene_sedan_plate, R.string.scene_sedan_lights),
    SUV(R.string.shape_suv, R.drawable.scene_suv_studio, R.drawable.scene_suv_black, R.drawable.scene_suv_paint,
            R.string.scene_suv_plate, R.string.scene_suv_lights),
    VAN(R.string.shape_van, R.drawable.scene_van_studio, R.drawable.scene_van_black, R.drawable.scene_van_paint,
            R.string.scene_van_plate, R.string.scene_van_lights);

    final int title;
    final int studio;
    final int black;
    /** Maske der lackierten Flächen. */
    final int paint;
    /** Ecken des Kennzeichens und Lage der Scheinwerfer in Bildpunkten. */
    final int plate;
    final int lights;

    BodyShape(int title, int studio, int black, int paint, int plate, int lights) {
        this.title = title;
        this.studio = studio;
        this.black = black;
        this.paint = paint;
        this.plate = plate;
        this.lights = lights;
    }

    BodyShape next(int step) {
        return values()[(ordinal() + step + values().length) % values().length];
    }
}
