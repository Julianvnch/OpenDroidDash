package app.opendroiddash.radio;

import android.content.Context;

import app.opendroiddash.R;

/** Wählbare Ansichten der Radio-Seite. Lichtmaße in dp des ganzen Bildschirms. */
enum RadioStyle {
    LIST(R.string.radio_style_list, R.layout.radio_list, R.drawable.radio_preview_list, 270, 230, 640, 460, 0.3f),
    SCALE(R.string.radio_style_scale, R.layout.radio_scale, R.drawable.radio_preview_scale, 560, 330, 420, 210, 0.42f),
    STAGE(R.string.radio_style_stage, R.layout.radio_stage, R.drawable.radio_preview_stage, 560, 230, 560, 330, 0.34f),
    GAUGE(R.string.radio_style_gauge, R.layout.radio_gauge, R.drawable.radio_preview_gauge, 560, 300, 430, 300, 0.36f),
    CLASSIC(R.string.radio_style_classic, R.layout.radio_classic, R.drawable.radio_preview_classic,
            560, 240, 560, 240, 0.2f),
    PURE(R.string.radio_style_pure, R.layout.radio_pure, R.drawable.radio_preview_pure, 560, 560, 640, 330, 0.5f);

    private static final String KEY = "style";

    final int title;
    final int layout;
    final int preview;
    final float lightX;
    final float lightY;
    final float lightWidth;
    final float lightHeight;
    final float lightStrength;

    RadioStyle(int title, int layout, int preview, float lightX, float lightY, float lightWidth, float lightHeight,
            float lightStrength) {
        this.title = title;
        this.layout = layout;
        this.preview = preview;
        this.lightX = lightX;
        this.lightY = lightY;
        this.lightWidth = lightWidth;
        this.lightHeight = lightHeight;
        this.lightStrength = lightStrength;
    }

    static RadioStyle load(Context context) {
        String saved = Stations.prefs(context).getString(KEY, "");
        for (RadioStyle style : values()) {
            if (style.name().equals(saved)) {
                return style;
            }
        }
        return LIST;
    }

    void save(Context context) {
        Stations.prefs(context).edit().putString(KEY, name()).apply();
    }
}
