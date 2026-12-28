package app.opendroiddash.ui;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import app.opendroiddash.Personal;
import app.opendroiddash.R;

/** Akzentfarbe, Hintergrund und Schrift. Das Tag einer Fläche bestimmt ihren Hintergrund. */
public final class Look {
    public static final int[] ACCENTS = {0xFFFFFFFF, 0xFF7FB2FF, 0xFFF50537, 0xFF35C759, 0xFFC8F542};
    /** Namen in personal.xml, in der Reihenfolge von {@link #ACCENTS}. */
    private enum Accent { WHITE, BLUE, RED, GREEN, VOLT }

    private static final String KEY_ACCENT = "accent";
    private static final String KEY_BLACK = "black";

    public final int accent;
    /** true: reines Schwarz, false: Studiolicht. */
    public final boolean black;

    private Look(int accent, boolean black) {
        this.accent = accent;
        this.black = black;
    }

    public static Look load(Context context) {
        SharedPreferences prefs = prefs(context);
        return new Look(known(prefs.getInt(KEY_ACCENT, 0),
                ACCENTS[Personal.choice(context, R.string.personal_accent, Accent.values(), Accent.VOLT).ordinal()]),
                prefs.getBoolean(KEY_BLACK, false));
    }

    /** Ohne eigene Wahl gilt die Vorgabe. */
    private static int known(int color, int standard) {
        for (int accent : ACCENTS) {
            if (accent == color) {
                return color;
            }
        }
        return standard;
    }

    public static void setAccent(Context context, int color) {
        prefs(context).edit().putInt(KEY_ACCENT, color).apply();
    }

    public static void setBlack(Context context, boolean black) {
        prefs(context).edit().putBoolean(KEY_BLACK, black).apply();
    }

    boolean sameAs(Look other) {
        return accent == other.accent && black == other.black;
    }

    /** Einmal je View aufrufen. Fetter Text im Layout wird zur mittleren Schriftstärke. */
    void apply(View view) {
        if (view instanceof TextView) {
            TextView text = (TextView) view;
            Typeface current = text.getTypeface();
            text.setTypeface(current != null && current.isBold()
                    ? Fonts.medium(view.getContext()) : Fonts.regular(view.getContext()));
        }
        if ("tile".equals(view.getTag())) {
            view.setBackground(new TileDrawable(
                    view.getResources().getDisplayMetrics().density, accent));
        } else if ("accent".equals(view.getTag())) {
            view.setBackgroundColor(accent);
        } else if ("fade_right".equals(view.getTag())) {
            int color = accent & 0xFFFFFF;
            view.setBackground(new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                    new int[]{0x52000000 | color, 0x14000000 | color, color}));
        } else if (view instanceof AmbientView) {
            ((AmbientView) view).setColor(accent);
        }
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                apply(group.getChildAt(i));
            }
        }
    }

    private static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences("style", Context.MODE_PRIVATE);
    }
}
