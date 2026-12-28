package app.opendroiddash.ui;

import android.content.Context;
import android.content.res.Resources;
import android.content.res.TypedArray;
import android.graphics.Color;

import app.opendroiddash.R;

/**
 * Farben aus colors.xml für alles, was selbst gezeichnet wird. Ein neues Aussehen, auch ein helles, beginnt
 * dadurch an einer einzigen Stelle. Instrumente mit eigenem Zifferblatt bringen ihre Farben selbst mit.
 */
public final class Palette {
    private static int text;
    private static int secondary;
    private static int ground;
    private static int surface;
    private static int tileTop;
    private static int tileBottom;
    private static int tileLifted;
    private static int[] roads;
    private static int[] roadsBright;
    private static int[] roadsFar;
    private static int[] roadsNear;
    private static int[] roadsTrip;

    private Palette() {
    }

    /** Beim Start der App, bevor eine Seite entsteht. */
    @SuppressWarnings("deprecation") // Der Ersatz existiert erst ab API 23.
    public static void load(Context context) {
        Resources resources = context.getResources();
        text = resources.getColor(R.color.text);
        secondary = resources.getColor(R.color.text_secondary);
        ground = resources.getColor(R.color.background);
        surface = resources.getColor(R.color.surface);
        tileTop = resources.getColor(R.color.tile_top);
        tileBottom = resources.getColor(R.color.tile_bottom);
        tileLifted = resources.getColor(R.color.tile_lifted);
        roads = colors(resources, R.array.roads);
        roadsBright = colors(resources, R.array.roads_bright);
        roadsFar = colors(resources, R.array.roads_far);
        roadsNear = colors(resources, R.array.roads_near);
        roadsTrip = colors(resources, R.array.roads_trip);
    }

    /** Text, Striche und Zeiger. */
    public static int text() {
        return text;
    }

    /** Feine Linien und Flächen, die sich nur leicht vom Hintergrund abheben. */
    public static int text(int alpha) {
        return with(text, alpha);
    }

    public static int secondary() {
        return secondary;
    }

    /** true bei hellem Aussehen, also dunkler Schrift auf hellem Grund. */
    public static boolean isLight() {
        return Color.green(ground) > Color.green(text);
    }

    /** Hintergrund der Seiten, auch als Ziel von Verläufen. */
    public static int ground() {
        return ground;
    }

    public static int ground(int alpha) {
        return with(ground, alpha);
    }

    /** Kerne von Punkten und Zeichen auf heller Fläche. */
    public static int surface() {
        return surface;
    }

    static int tileTop() {
        return tileTop;
    }

    static int tileBottom() {
        return tileBottom;
    }

    static int tileLifted() {
        return tileLifted;
    }

    /** Vier Farben von der Nebenstraße bis zur Autobahn, für die Karte auf der Startseite. */
    public static int[] roads(boolean bright) {
        return bright ? roadsBright : roads;
    }

    /** Wie {@link #roads}, für „Meine Straßen“: die ganze Stadt oder die nähere Umgebung. */
    public static int[] driven(boolean near) {
        return near ? roadsNear : roadsFar;
    }

    /** Wie {@link #roads}, hinter der Strecke einer Fahrt. */
    public static int[] trip() {
        return roadsTrip;
    }

    private static int with(int color, int alpha) {
        return alpha << 24 | color & 0xFFFFFF;
    }

    private static int[] colors(Resources resources, int id) {
        TypedArray array = resources.obtainTypedArray(id);
        int[] colors = new int[array.length()];
        for (int i = 0; i < colors.length; i++) {
            colors[i] = array.getColor(i, 0);
        }
        array.recycle();
        return colors;
    }
}
