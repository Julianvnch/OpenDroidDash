package app.opendroiddash.street;

import java.io.IOException;

/**
 * Verfolgt eine Fahrt und merkt sich die befahrenen Straßenstücke. Zwischen zwei GPS-Punkten wird alle paar Meter
 * nachgesehen, sonst blieben in Kurven Lücken. Ohne Android-Abhängigkeit, damit testbar.
 */
public final class RoadTrack {
    private static final double STEP_M = 4;
    /** Kürzere Wege sind eher ein GPS-Fehler als eine Richtung. */
    private static final double MIN_STEP_M = 4;
    /** Größere Lücken, etwa ein Tunnel, werden nicht überbrückt. */
    private static final double MAX_GAP_M = 150;
    /** So viel eines Stücks muss gefahren sein, sonst leuchtet nach dem Abbiegen die ganze restliche Straße. */
    private static final double MIN_PART = 0.25;

    private final StreetMap map;
    private final DrivenRoads roads;
    private final RoadMatcher matcher;
    private final StreetMap.Segment current = new StreetMap.Segment();
    private double from;
    private double to;
    private int street = -1;
    private double lastLat = Double.NaN;
    private double lastLon;

    RoadTrack(StreetMap map, DrivenRoads roads) {
        this.map = map;
        this.roads = roads;
        matcher = new RoadMatcher(map);
    }

    /** Die nächste Strecke beginnt woanders. */
    public void reset() {
        lastLat = Double.NaN;
        current.end = 0;
        street = -1;
    }

    public void add(double latitude, double longitude, long time) throws IOException {
        if (Double.isNaN(lastLat)) {
            lastLat = latitude;
            lastLon = longitude;
            return;
        }
        double y = (latitude - lastLat) * 111320;
        double x = (longitude - lastLon) * 111320 * Math.cos(Math.toRadians(latitude));
        double way = Math.hypot(x, y);
        if (way < MIN_STEP_M) {
            return;
        }
        if (way > MAX_GAP_M) {
            reset();
        } else {
            double heading = Math.toDegrees(Math.atan2(x, y));
            int steps = (int) Math.ceil(way / STEP_M);
            for (int i = 1; i <= steps; i++) {
                double part = i / (double) steps;
                step(lastLat + (latitude - lastLat) * part, lastLon + (longitude - lastLon) * part, heading, time);
            }
        }
        lastLat = latitude;
        lastLon = longitude;
    }

    private void step(double latitude, double longitude, double heading, long time) throws IOException {
        if (!matcher.find(latitude, longitude, heading)) {
            current.end = 0;
            street = -1;
            return;
        }
        StreetMap.Segment found = matcher.segment;
        if (found.end != current.end) {
            current.set(found);
            from = found.along;
            to = found.along;
        }
        from = Math.min(from, found.along);
        to = Math.max(to, found.along);
        // Eine neue Straße zählt erst beim zweiten Mal, damit Querstraßen dunkel bleiben.
        boolean confirmed = map.street(found.line) == street;
        street = map.street(found.line);
        if (confirmed && (to - from) * found.length + STEP_M >= found.length * MIN_PART) {
            StreetMap.Segment driven = new StreetMap.Segment();
            driven.set(found);
            roads.add(driven, time);
        }
    }
}
