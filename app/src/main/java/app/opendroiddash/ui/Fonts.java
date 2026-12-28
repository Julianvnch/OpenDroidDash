package app.opendroiddash.ui;

import android.content.Context;
import android.graphics.Typeface;

/** Schrift Barlow aus den Assets; Schriften als Ressource gibt es erst ab Android 8. */
public final class Fonts {
    private static Typeface light;
    private static Typeface regular;
    private static Typeface medium;

    private Fonts() {
    }

    public static Typeface light(Context context) {
        if (light == null) {
            light = load(context, "Light");
        }
        return light;
    }

    public static Typeface regular(Context context) {
        if (regular == null) {
            regular = load(context, "Regular");
        }
        return regular;
    }

    public static Typeface medium(Context context) {
        if (medium == null) {
            medium = load(context, "Medium");
        }
        return medium;
    }

    private static Typeface load(Context context, String weight) {
        return Typeface.createFromAsset(context.getAssets(), "fonts/Barlow-" + weight + ".ttf");
    }
}
