package app.opendroiddash.street;

import java.util.HashMap;
import java.util.Map;

/**
 * Bestimmt aus den GPS-Punkten die befahrene Straße und ihr Tempolimit. Es zählen Abstand und Fahrtrichtung; die
 * bisherige Straße hat einen Vorteil, damit der Name an Kreuzungen nicht springt.
 */
final class StreetFinder {
    static final double RADIUS_M = 40;
    /** So lange bleibt der Name ohne neue Zuordnung stehen, etwa im Tunnel oder auf Auffahrten. */
    static final long KEEP_MS = 12000;

    /** Aufschlag in Metern, wenn die Straße quer zur Fahrtrichtung liegt. */
    private static final double CROSSING_COST = 45;
    static final double CURRENT_BONUS = 7;
    /** Fahrtrichtung aus dem zurückgelegten Weg, erst ab dieser Strecke. */
    private static final double HEADING_AFTER_M = 14;
    private static final int STANDSTILL_KMH = 3;

    private final StreetMap map;
    private int current;
    private int candidate;
    private StreetInfo info = StreetInfo.NONE;
    private int newLimit;
    private long confirmedAt;
    private double anchorLat = Double.NaN;
    private double anchorLon;
    private double heading = Double.NaN;

    StreetFinder(StreetMap map) {
        this.map = map;
    }

    /**
     * @param timeMs       muss fortlaufen, der Nullpunkt ist egal
     * @param minuteOfWeek Ortszeit in Minuten seit Montag 0 Uhr, für zeitabhängige Tempolimits
     */
    StreetInfo update(double latitude, double longitude, int kmh, long timeMs, int minuteOfWeek) {
        // Im Stand wandert die GPS-Position, die Straße bleibt dieselbe.
        if (kmh < STANDSTILL_KMH && current != 0) {
            confirmedAt = timeMs;
            return info;
        }
        updateHeading(latitude, longitude);
        Map<Integer, Match> matches = matches(latitude, longitude);
        Match best = best(matches);
        int before = current;
        int street = best == null ? 0 : map.street(best.line);
        if (street == 0) {
            candidate = 0;
            if (timeMs - confirmedAt > KEEP_MS) {
                current = 0;
            }
        } else if (street == current || street == candidate || current == 0) {
            current = street;
            candidate = 0;
            confirmedAt = timeMs;
        } else {
            candidate = street;
            best = matches.get(current);
        }
        StreetInfo seen = best == null ? StreetInfo.NONE : map.info(best.line, best.forward, minuteOfWeek);
        // Auf Auffahrten bleibt der letzte Name kurz stehen, das alte Limit nicht.
        StreetInfo text = current == 0 ? StreetInfo.NONE
                : best != null && map.street(best.line) == current ? seen : info;
        info = new StreetInfo(text.street, text.number, text.place, current != before ? seen.limit : confirmed(seen.limit));
        newLimit = seen.limit;
        return info;
    }

    /** Auf derselben Straße muss ein neues Limit zweimal nacheinander gesehen werden. */
    private int confirmed(int limit) {
        return limit == newLimit || info.street.isEmpty() ? limit : info.limit;
    }

    private void updateHeading(double latitude, double longitude) {
        if (!Double.isNaN(anchorLat)) {
            double y = (latitude - anchorLat) * 111320;
            double x = (longitude - anchorLon) * 111320 * Math.cos(Math.toRadians(latitude));
            double moved = Math.hypot(x, y);
            if (moved < HEADING_AFTER_M) {
                return;
            }
            // Nach einem Sprung, etwa hinter einem Tunnel, ist die Richtung unbekannt.
            heading = moved > 150 ? Double.NaN : Math.toDegrees(Math.atan2(x, y));
        }
        anchorLat = latitude;
        anchorLon = longitude;
    }

    /** Günstigstes Straßenstück einer Straße. */
    private static final class Match {
        int line;
        double cost = Double.MAX_VALUE;
        /** Fahrt in Zeichenrichtung, null wenn unbekannt. */
        Boolean forward;
    }

    private Map<Integer, Match> matches(double latitude, double longitude) {
        Map<Integer, Match> matches = new HashMap<>();
        map.visit(latitude, longitude, RADIUS_M, segment -> {
            int line = segment.line;
            Match match = matches.get(map.street(line));
            if (match == null) {
                match = new Match();
                matches.put(map.street(line), match);
            }
            double angle = angle(segment.bearing, heading);
            double cost = segment.meters + turnCost(angle, map.isOneway(line));
            if (cost < match.cost) {
                match.line = line;
                match.cost = cost;
                match.forward = Double.isNaN(angle) ? null : angle <= 90;
            }
        });
        return matches;
    }

    private Match best(Map<Integer, Match> matches) {
        Match best = null;
        double bestCost = RADIUS_M;
        for (Map.Entry<Integer, Match> entry : matches.entrySet()) {
            double cost = entry.getValue().cost - (entry.getKey() == current ? CURRENT_BONUS : 0);
            if (cost < bestCost) {
                bestCost = cost;
                best = entry.getValue();
            }
        }
        return best;
    }

    /** Winkel zwischen Fahrt- und Zeichenrichtung, 0 bis 180 Grad. */
    static double angle(double bearing, double heading) {
        double angle = Math.abs((bearing - heading) % 360);
        return angle > 180 ? 360 - angle : angle;
    }

    static double turnCost(double angle, boolean oneway) {
        if (Double.isNaN(angle)) {
            return 0;
        }
        double turn = !oneway && angle > 90 ? 180 - angle : angle;
        return Math.min(1, turn / 90) * CROSSING_COST;
    }
}
