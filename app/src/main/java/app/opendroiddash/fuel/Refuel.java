package app.opendroiddash.fuel;

/** Einmal Tanken. */
final class Refuel {
    /** Zeitpunkt der Eingabe, zugleich Kennung. */
    final long time;
    final int km;
    final int centiliters;
    final int cents;
    /** Nur zwischen zwei vollen Tanks lässt sich der Verbrauch berechnen. */
    final boolean full;

    Refuel(long time, int km, int centiliters, int cents, boolean full) {
        this.time = time;
        this.km = km;
        this.centiliters = centiliters;
        this.cents = cents;
        this.full = full;
    }

    String write() {
        return time + ";" + km + ";" + centiliters + ";" + cents + ";" + (full ? 1 : 0);
    }

    /** @return null bei unlesbarer Zeile */
    static Refuel read(String line) {
        String[] parts = line.trim().split(";");
        try {
            return parts.length != 5 ? null : new Refuel(Long.parseLong(parts[0]), Integer.parseInt(parts[1]),
                    Integer.parseInt(parts[2]), Integer.parseInt(parts[3]), parts[4].equals("1"));
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
