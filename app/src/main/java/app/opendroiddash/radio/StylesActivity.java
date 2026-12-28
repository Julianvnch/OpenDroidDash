package app.opendroiddash.radio;

import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import app.opendroiddash.R;
import app.opendroiddash.ui.TileDrawable;

/** Auswahl der Radio-Ansicht. Ein Tipp übernimmt sie und führt zurück zum Radio. */
public final class StylesActivity extends RadioPage {
    private static final int COLUMNS = 3;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setUp(R.layout.activity_radio_styles, R.string.radio_styles);
        RadioStyle current = RadioStyle.load(this);
        ViewGroup rows = findViewById(R.id.radio_style_rows);
        int gap = Math.round(dp(16));
        LinearLayout row = null;
        for (RadioStyle style : RadioStyle.values()) {
            int column = style.ordinal() % COLUMNS;
            if (column == 0) {
                row = new LinearLayout(this);
                LinearLayout.LayoutParams size =
                        new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1);
                size.topMargin = style.ordinal() == 0 ? 0 : Math.round(dp(18));
                rows.addView(row, size);
            }
            View item = getLayoutInflater().inflate(R.layout.radio_style_item, row, false);
            applyLook(item);
            ((LinearLayout.LayoutParams) item.getLayoutParams()).setMarginStart(column == 0 ? 0 : gap);
            ((ImageView) item.findViewById(R.id.style_preview)).setImageResource(style.preview);
            ((TextView) item.findViewById(R.id.style_name)).setText(style.title);
            View frame = item.findViewById(R.id.style_frame);
            TileDrawable.setActiveFrame(frame, style == current);
            frame.setContentDescription(getString(style.title));
            frame.setOnClickListener(v -> {
                style.save(this);
                finish();
            });
            row.addView(item);
        }
    }
}
