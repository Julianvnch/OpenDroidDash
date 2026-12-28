package app.opendroiddash.speed;

import app.opendroiddash.street.StreetInfo;

/** Rechnet GPS-Geschwindigkeit in die Anzeige um. Ohne Android-Abhängigkeit, damit testbar. */
public final class SpeedLogic {
    /** Nach dieser Zeit ohne neuen Wert gilt der alte nicht mehr, zum Beispiel im Tunnel. */
    static final long STALE_AFTER_MS = 4000;

    private static final float STANDSTILL_KMH = 2;

    /** Erst darüber warnt die Anzeige, Wunsch des Fahrers. */
    private static final int TOLERANCE_KMH = 19;

    private SpeedLogic() {
    }

    /** GPS rauscht im Stand um bis zu 2 km/h; das wird als 0 angezeigt. */
    public static int toKmh(float metersPerSecond) {
        float kmh = metersPerSecond * 3.6f;
        return kmh < STANDSTILL_KMH ? 0 : Math.round(kmh);
    }

    static boolean isTooFast(int kmh, int limit) {
        return limit != StreetInfo.UNKNOWN && limit != StreetInfo.UNLIMITED && kmh - limit > TOLERANCE_KMH;
    }
}
