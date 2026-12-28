package app.opendroiddash.ui;

import android.content.Context;
import android.text.SpannableString;
import android.text.style.ForegroundColorSpan;
import android.text.style.RelativeSizeSpan;
import android.util.AttributeSet;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import app.opendroiddash.R;

/** Eigene Tasten statt der Android-Tastatur: groß genug fürs Auto und immer gleich angeordnet. */
public final class KeyPad extends LinearLayout {
    public static final String BACK = "<";
    public static final String NEXT = ">";

    public interface Listener {
        void onKey(String key);

        /** Zweite Belegung, etwa "0+": kurz 0, lang +. */
        default void onLongKey(String key) {
            onKey(key);
        }
    }

    public KeyPad(Context context, AttributeSet attributes) {
        super(context, attributes);
        setOrientation(VERTICAL);
    }

    /**
     * @param rows je Reihe die Tasten, durch Leerzeichen getrennt; {@link #BACK} und {@link #NEXT}
     *     sind Pfeile, ein zweites Zeichen gilt bei langem Druck
     */
    public void setUp(Look look, float gapDp, Listener listener, String... rows) {
        int gap = Math.round(gapDp * getResources().getDisplayMetrics().density);
        for (int i = 0; i < rows.length; i++) {
            LinearLayout row = new LinearLayout(getContext());
            LayoutParams rowSize = new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1);
            rowSize.topMargin = i == 0 ? 0 : gap;
            addView(row, rowSize);
            String[] keys = rows[i].split(" ");
            for (int k = 0; k < keys.length; k++) {
                String key = keys[k];
                View button = create(key);
                look.apply(button);
                button.setOnClickListener(v -> {
                    v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
                    listener.onKey(key.substring(0, 1));
                });
                if (key.length() > 1) {
                    button.setOnLongClickListener(v -> {
                        listener.onLongKey(key.substring(1));
                        return true;
                    });
                }
                LayoutParams size = new LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1);
                size.setMarginStart(k == 0 ? 0 : gap);
                row.addView(button, size);
            }
        }
    }

    /** Die zweite Belegung steht klein und grau daneben. */
    private static CharSequence label(String key) {
        if (key.length() == 1) {
            return key;
        }
        SpannableString label = new SpannableString(key.charAt(0) + " " + key.substring(1));
        label.setSpan(new RelativeSizeSpan(0.7f), 1, label.length(), 0);
        label.setSpan(new ForegroundColorSpan(Palette.secondary()), 1, label.length(), 0);
        return label;
    }

    private View create(String key) {
        View button;
        if (key.equals(BACK) || key.equals(NEXT)) {
            ImageButton image = new ImageButton(getContext());
            image.setImageResource(key.equals(BACK) ? R.drawable.ic_backspace : R.drawable.ic_next);
            image.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
            int inset = Math.round(16 * getResources().getDisplayMetrics().density);
            image.setPadding(inset, inset, inset, inset);
            image.setContentDescription(getResources().getString(key.equals(BACK) ? R.string.delete : R.string.key_next));
            button = image;
        } else {
            TextView text = new TextView(getContext());
            text.setText(label(key));
            text.setTextColor(Palette.text());
            text.setTextSize(32);
            text.setGravity(Gravity.CENTER);
            text.setClickable(true);
            text.setFocusable(true);
            button = text;
        }
        button.setTag("tile");
        return button;
    }
}
