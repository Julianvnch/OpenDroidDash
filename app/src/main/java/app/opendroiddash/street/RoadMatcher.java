package app.opendroiddash.street;

/** Setzt GPS-Punkte auf das wahrscheinlichste Straßenstück. Ohne Android-Abhängigkeit, damit testbar. */
public final class RoadMatcher {
    private static final double RADIUS_M = 25;

    private final StreetMap map;
    final StreetMap.Segment segment = new StreetMap.Segment();
    /** Straße des letzten Punkts, sie hat einen Vorteil. */
    private int street;
    private double direction;

    public RoadMatcher(StreetMap map) {
        this.map = map;
    }

    /**
     * @param heading Fahrtrichtung in Grad oder NaN
     * @return false abseits aller Straßen, etwa auf einem Parkplatz
     */
    public boolean find(double latitude, double longitude, double heading) {
        double[] best = {RADIUS_M};
        map.visit(latitude, longitude, RADIUS_M, found -> {
            double cost = found.meters
                    + StreetFinder.turnCost(StreetFinder.angle(found.bearing, heading), map.isOneway(found.line))
                    - (street != 0 && map.street(found.line) == street ? StreetFinder.CURRENT_BONUS : 0);
            if (cost < best[0]) {
                best[0] = cost;
                segment.set(found);
            }
        });
        if (best[0] == RADIUS_M) {
            street = 0;
            return false;
        }
        street = map.street(segment.line);
        direction = StreetFinder.angle(segment.bearing, heading) > 90 ? segment.bearing + 180 : segment.bearing;
        return true;
    }

    /** Ort auf der Straße. */
    public double latitude() {
        return map.latitude(segment);
    }

    public double longitude() {
        return map.longitude(segment);
    }

    /** Richtung der Straße in Fahrtrichtung. */
    public double direction() {
        return direction;
    }
}
