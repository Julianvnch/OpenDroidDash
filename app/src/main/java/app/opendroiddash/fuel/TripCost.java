package app.opendroiddash.fuel;

import android.content.Context;

/** Ungefähre Spritkosten einer Strecke aus dem Tankbuch, für andere Seiten. */
public final class TripCost {
    private final FuelBook book;

    private TripCost(FuelBook book) {
        this.book = book;
    }

    /** Nicht im UI-Thread aufrufen. */
    public static TripCost load(Context context) {
        return new TripCost(FuelStore.load(context));
    }

    /** Betrag oder 0, solange der Verbrauch nicht bekannt ist. */
    public double of(long start, double meters) {
        return book.costPer100At(start) * meters / 100_000;
    }

    public static String text(double euro) {
        return euro == 0 ? "–" : "≈ " + FuelTexts.money(euro);
    }
}
