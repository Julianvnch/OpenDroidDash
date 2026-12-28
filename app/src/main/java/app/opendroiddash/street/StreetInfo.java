package app.opendroiddash.street;

/** Was über den Standort bekannt ist. Unbekanntes ist leer oder {@link #UNKNOWN}. */
public final class StreetInfo {
    public static final int UNKNOWN = 0;
    /** Kein Tempolimit, etwa auf der Autobahn. */
    public static final int UNLIMITED = 255;
    public static final StreetInfo NONE = new StreetInfo("", "", "", UNKNOWN);

    /** Straßenname; auf der Autobahn und ohne Namen die Nummer. */
    public final String street;
    /** Nummer der Autobahn oder Bundesstraße, etwa „B 66“. */
    public final String number;
    /** Gemeinde, in Großstädten mit Stadtbezirk. */
    public final String place;
    /** Tempolimit in km/h. */
    public final int limit;

    StreetInfo(String street, String number, String place, int limit) {
        this.street = street;
        this.number = number;
        this.place = place;
        this.limit = limit;
    }
}
