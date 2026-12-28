package app.opendroiddash.fuel;



import app.opendroiddash.util.Words;

/** Schreibweise von Mengen, Beträgen und Tagen. */
final class FuelTexts {
    private FuelTexts() {
    }

    static String liters(int centiliters) {
        return Words.format("%.2f l", centiliters / 100.0);
    }

    static String money(double euro) {
        return Words.money("%,.2f", euro);
    }

    static String km(int km) {
        return Words.format("%,d km", km);
    }

    static String consumption(double liters) {
        return liters == 0 ? "–" : Words.format("%.1f l", liters);
    }

    /** Tankstellen rechnen mit Zehntelcent. */
    static String price(int cents, int centiliters) {
        return centiliters == 0 ? "–"
                : Words.money("%.3f", (double) cents / centiliters);
    }

    static String driven(int km) {
        return km <= 0 ? "" : "+" + km(km);
    }

    static String day(long time) {
        return Words.day(Words.pattern("yMMMd"), time);
    }

    static String shortDay(long time) {
        return Words.date(Words.pattern("yyMMdd"), time);
    }
}
