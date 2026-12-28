package app.opendroiddash.car;

import android.content.Context;
import android.content.Intent;
import android.graphics.Matrix;
import android.graphics.drawable.GradientDrawable;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import app.opendroiddash.R;
import app.opendroiddash.ui.Palette;
import app.opendroiddash.ui.TileDrawable;

/** Reiter „Mein Auto“ der Einstellungen: Vorschau, Form, Lackfarben, Kennzeichen und Begrüßung. */
public final class CarSection {
    /** Ausschnitt des Bilds rund um das Auto, in Bildpunkten. */
    private static final float CROP_LEFT = 495;
    private static final float CROP_TOP = 95;
    private static final float CROP_WIDTH = 897;
    private static final int COLUMNS = 2;

    /** Gibt einer nachträglich eingefügten Fläche Schrift und Hintergrund. */
    public interface Styler {
        void apply(View view);
    }

    private final View section;
    private final boolean black;
    private final View[] swatches = new View[BodyColor.values().length];

    public CarSection(View section, boolean black, Styler styler) {
        this.section = section;
        this.black = black;
        ViewGroup rows = section.findViewById(R.id.car_colors);
        int gap = Math.round(12 * section.getResources().getDisplayMetrics().density);
        LinearLayout row = null;
        for (BodyColor color : BodyColor.values()) {
            int column = color.ordinal() % COLUMNS;
            if (column == 0) {
                row = new LinearLayout(section.getContext());
                LinearLayout.LayoutParams size =
                        new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1);
                size.topMargin = color.ordinal() == 0 ? 0 : gap;
                rows.addView(row, size);
            }
            View swatch = LayoutInflater.from(section.getContext()).inflate(R.layout.item_swatch, row, false);
            styler.apply(swatch);
            ((TextView) swatch.findViewById(R.id.swatch_name)).setText(color.title);
            GradientDrawable dot = new GradientDrawable();
            dot.setShape(GradientDrawable.OVAL);
            dot.setColor(color.color);
            dot.setStroke(gap / 10, Palette.text(0x59));
            swatch.findViewById(R.id.swatch_color).setBackground(dot);
            swatch.setOnClickListener(v -> {
                MyCar.save(section.getContext(), color);
                show();
            });
            LinearLayout.LayoutParams size =
                    new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1);
            size.setMarginStart(column == 0 ? 0 : gap);
            row.addView(swatch, size);
            swatches[color.ordinal()] = swatch;
        }
        section.findViewById(R.id.car_shape_previous).setOnClickListener(v -> changeShape(-1));
        section.findViewById(R.id.car_shape_next).setOnClickListener(v -> changeShape(1));
        section.findViewById(R.id.car_plate_row).setOnClickListener(v ->
                v.getContext().startActivity(new Intent(v.getContext(), PlateActivity.class)));
        section.findViewById(R.id.car_greeting).setOnClickListener(v -> {
            Greeting.setOn(v.getContext(), !Greeting.isOn(v.getContext()));
            show();
        });
        ImageView image = section.findViewById(R.id.car_image);
        image.addOnLayoutChangeListener((v, left, top, right, bottom, a, b, c, d) -> {
            Matrix matrix = new Matrix();
            matrix.postTranslate(-CROP_LEFT, -CROP_TOP);
            matrix.postScale((right - left) / CROP_WIDTH, (right - left) / CROP_WIDTH);
            image.setImageMatrix(matrix);
        });
    }

    private void changeShape(int step) {
        Context context = section.getContext();
        MyCar.save(context, MyCar.load(context).shape.next(step));
        show();
    }

    public void show() {
        MyCar car = MyCar.load(section.getContext());
        ((TextView) section.findViewById(R.id.car_shape)).setText(car.shape.title);
        for (BodyColor color : BodyColor.values()) {
            TileDrawable.setActive(swatches[color.ordinal()], color == car.color);
        }
        ((PlateView) section.findViewById(R.id.car_plate)).show(car.plate);
        boolean greeting = Greeting.isOn(section.getContext());
        TileDrawable.setSelected(section.findViewById(R.id.car_greeting), greeting);
        ((TextView) section.findViewById(R.id.car_greeting_state)).setText(
                greeting ? R.string.greeting_on : R.string.greeting_off);
        CarImage.show(section.findViewById(R.id.car_image), black);
    }
}
