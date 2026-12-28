package app.opendroiddash.fuel;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.List;

/** Alle Tankvorgänge und was sich daraus berechnen lässt. Ohne Android-Abhängigkeit, damit testbar. */
final class FuelBook {
    /** Der älteste zuerst. */
    final List<Refuel> entries = new ArrayList<>();

    static FuelBook parse(String text) {
        FuelBook book = new FuelBook();
        for (String line : text.split("\n")) {
            Refuel entry = Refuel.read(line);
            if (entry != null) {
                book.entries.add(entry);
            }
        }
        book.sort();
        return book;
    }

    String format() {
        StringBuilder text = new StringBuilder();
        for (Refuel entry : entries) {
            text.append(entry.write()).append('\n');
        }
        return text.toString();
    }

    private void sort() {
        Collections.sort(entries, (a, b) -> Long.compare(a.time, b.time));
    }

    Refuel at(long time) {
        for (Refuel entry : entries) {
            if (entry.time == time) {
                return entry;
            }
        }
        return null;
    }

    Refuel last() {
        return entries.isEmpty() ? null : entries.get(entries.size() - 1);
    }

    void put(Refuel entry) {
        remove(entry.time);
        entries.add(entry);
        sort();
    }

    void remove(long time) {
        entries.remove(at(time));
    }

    /** Der Kilometerstand muss zwischen den Einträgen davor und danach liegen. */
    boolean fits(long time, int km, long ignored) {
        for (Refuel entry : entries) {
            if (entry.time != ignored && (entry.time < time ? entry.km >= km : entry.km <= km)) {
                return false;
            }
        }
        return true;
    }

    /** Liter je 100 km seit dem vorigen vollen Tank, 0 wenn nicht berechenbar. */
    double consumption(int index) {
        int before = fullBefore(index);
        return before < 0 || !entries.get(index).full ? 0 : per100(before, index, false);
    }

    private int fullBefore(int index) {
        for (int i = index - 1; i >= 0; i--) {
            if (entries.get(i).full) {
                return i;
            }
        }
        return -1;
    }

    /** Über die ganze Zeit, 0 wenn nicht berechenbar. */
    double averageConsumption() {
        return overall(false);
    }

    /** Euro je 100 km über die ganze Zeit, 0 wenn nicht berechenbar. */
    double costPer100() {
        return overall(true);
    }

    private double overall(boolean money) {
        int last = fullBefore(entries.size());
        int first = 0;
        while (first < last && !entries.get(first).full) {
            first++;
        }
        return first >= last ? 0 : per100(first, last, money);
    }

    /** Was nach dem ersten vollen Tank nachgetankt wurde, ist auf der Strecke verbraucht worden. */
    private double per100(int from, int to, boolean money) {
        long sum = 0;
        for (int i = from + 1; i <= to; i++) {
            sum += money ? entries.get(i).cents : entries.get(i).centiliters;
        }
        int km = entries.get(to).km - entries.get(from).km;
        return km <= 0 ? 0 : (double) sum / km;
    }

    /**
     * Euro je 100 km zu diesem Zeitpunkt, 0 wenn nicht berechenbar: Verbrauch der Tankfüllung, mit der gefahren
     * wurde, mal deren Literpreis. Der laufende Tank zählt mit dem Durchschnitt.
     */
    double costPer100At(long time) {
        double liters = averageConsumption();
        for (int i = 0; i < entries.size(); i++) {
            if (entries.get(i).time > time && entries.get(i).full) {
                liters = consumption(i) > 0 ? consumption(i) : liters;
                break;
            }
        }
        return liters * pricePerLiterAt(time);
    }

    /** Im Tank ist, was zuletzt davor getankt wurde; vor dem ersten Eintrag gilt dessen Preis. */
    private double pricePerLiterAt(long time) {
        Refuel tanked = null;
        for (Refuel entry : entries) {
            if (entry.centiliters > 0 && (tanked == null || entry.time <= time)) {
                tanked = entry;
            }
        }
        return tanked == null ? 0 : (double) tanked.cents / tanked.centiliters;
    }

    /** Kilometer seit dem Eintrag davor, 0 beim ersten. */
    int kmSince(int index) {
        return index == 0 ? 0 : entries.get(index).km - entries.get(index - 1).km;
    }

    int centsInYear(int year) {
        int cents = 0;
        Calendar calendar = Calendar.getInstance();
        for (Refuel entry : entries) {
            calendar.setTimeInMillis(entry.time);
            cents += calendar.get(Calendar.YEAR) == year ? entry.cents : 0;
        }
        return cents;
    }
}
