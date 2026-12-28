package app.opendroiddash.fuel;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import java.util.Calendar;

import app.opendroiddash.R;
import app.opendroiddash.ui.BaseActivity;
import app.opendroiddash.ui.TileDrawable;
import app.opendroiddash.util.Background;

/** Tankbuch: Verbrauch, Kosten und alle Tankvorgänge. */
public final class FuelActivity extends BaseActivity {
    /** So viel Abweichung vom Durchschnitt fällt nicht auf. */
    private static final double NORMAL = 0.03;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_fuel);
        View add = findViewById(R.id.fuel_add);
        TileDrawable.setActive(add, true);
        add.setOnClickListener(v -> startActivity(new Intent(this, RefuelActivity.class)));
        name(R.id.fuel_average, getString(R.string.fuel_average));
        name(R.id.fuel_cost, getString(R.string.fuel_cost));
        name(R.id.fuel_price, getString(R.string.fuel_price));
        name(R.id.fuel_year, getString(R.string.fuel_year, Calendar.getInstance().get(Calendar.YEAR)));
        name(R.id.fuel_km, getString(R.string.fuel_km));
    }

    /** Kein Eintrag der Symbolleiste. */
    @Override
    protected int railItem() {
        return 0;
    }

    @Override
    protected void onStart() {
        super.onStart();
        Context app = getApplicationContext();
        Background.run(() -> FuelStore.load(app), book -> {
            if (!isDestroyed()) {
                show(book);
            }
        });
    }

    private void show(FuelBook book) {
        Refuel last = book.last();
        findViewById(R.id.fuel_empty).setVisibility(last == null ? View.VISIBLE : View.GONE);
        findViewById(R.id.fuel_content).setVisibility(last == null ? View.GONE : View.VISIBLE);
        if (last == null) {
            return;
        }
        double average = book.averageConsumption();
        value(R.id.fuel_average, FuelTexts.consumption(average));
        value(R.id.fuel_cost, average == 0 ? "–" : FuelTexts.money(book.costPer100()));
        value(R.id.fuel_price, FuelTexts.price(last.cents, last.centiliters));
        value(R.id.fuel_year, FuelTexts.money(book.centsInYear(Calendar.getInstance().get(Calendar.YEAR)) / 100.0));
        value(R.id.fuel_km, FuelTexts.km(last.km));
        ((FuelChart) findViewById(R.id.fuel_chart)).show(book, look().accent);
        // Ohne zwei volle Tanks gibt es noch nichts zu zeichnen.
        findViewById(R.id.fuel_chart).setVisibility(average == 0 ? View.GONE : View.VISIBLE);
        ((TextView) findViewById(R.id.fuel_chart_title)).setText(
                average == 0 ? R.string.fuel_need_two : R.string.fuel_chart);
        ViewGroup list = findViewById(R.id.fuel_list);
        list.removeAllViews();
        for (int i = book.entries.size() - 1; i >= 0; i--) {
            Refuel entry = book.entries.get(i);
            View row = getLayoutInflater().inflate(R.layout.fuel_row, list, false);
            applyLook(row);
            text(row, R.id.fuel_row_day, FuelTexts.shortDay(entry.time));
            text(row, R.id.fuel_row_liters, FuelTexts.liters(entry.centiliters));
            text(row, R.id.fuel_row_cost, FuelTexts.money(entry.cents / 100.0));
            text(row, R.id.fuel_row_km, FuelTexts.driven(book.kmSince(i)));
            text(row, R.id.fuel_row_price, FuelTexts.price(entry.cents, entry.centiliters));
            double use = book.consumption(i);
            text(row, R.id.fuel_row_use, FuelTexts.consumption(use));
            ((TextView) row.findViewById(R.id.fuel_row_use)).setTextColor(useColor(use, average));
            row.setOnClickListener(v -> startActivity(RefuelActivity.edit(this, entry.time)));
            list.addView(row);
        }
    }

    /** Wie in Tank-Apps: sparsamer als sonst grün, durstiger rot, dazwischen weiß. */
    @SuppressWarnings("deprecation") // Die neue Fassung gibt es erst ab Android 6.
    private int useColor(double use, double average) {
        return getResources().getColor(use == 0 || Math.abs(use / average - 1) < NORMAL ? R.color.text
                : use < average ? R.color.connected : R.color.missed);
    }

    private static void text(View row, int id, String text) {
        ((TextView) row.findViewById(id)).setText(text);
    }

    private void name(int row, String name) {
        text(findViewById(row), R.id.value_name, name);
    }

    private void value(int row, String value) {
        text(findViewById(row), R.id.value, value);
    }
}
