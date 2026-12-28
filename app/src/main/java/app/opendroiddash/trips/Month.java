package app.opendroiddash.trips;

import java.util.Calendar;
import java.util.Map;

/** Rückblick auf einen Kalendermonat. Ohne Android-Abhängigkeit, damit testbar. */
final class Month {
    final long from;
    final long to;
    int trips;
    double meters;
    int seconds;
    double longestMeters;
    long longestStart;

    /** @param back 0 = Monat von {@code now}, 1 = der davor … */
    Month(long now, int back) {
        Calendar day = Calendar.getInstance();
        day.setTimeInMillis(now);
        day.set(Calendar.DAY_OF_MONTH, 1);
        day.set(Calendar.HOUR_OF_DAY, 0);
        day.set(Calendar.MINUTE, 0);
        day.set(Calendar.SECOND, 0);
        day.set(Calendar.MILLISECOND, 0);
        day.add(Calendar.MONTH, -back);
        from = day.getTimeInMillis();
        day.add(Calendar.MONTH, 1);
        to = day.getTimeInMillis();
    }

    boolean contains(long time) {
        return time >= from && time < to;
    }

    void addAll(Map<Long, TripLog.Entry> entries) {
        for (Map.Entry<Long, TripLog.Entry> entry : entries.entrySet()) {
            long start = entry.getKey();
            TripLog.Entry trip = entry.getValue();
            if (!contains(start)) {
                continue;
            }
            trips++;
            meters += trip.meters;
            seconds += trip.seconds;
            if (trip.meters > longestMeters) {
                longestMeters = trip.meters;
                longestStart = start;
            }
        }
    }
}
