package app.opendroiddash.sport;

import java.util.ArrayList;
import java.util.List;

/** Stoppuhr mit Runden. Bekommt die Uhrzeit von außen, damit testbar. */
final class LapWatch {
    /** Läuft weiter, während eine andere Seite offen ist. */
    static final LapWatch SHARED = new LapWatch();

    /** Dauer der fertigen Runden in Millisekunden. */
    final List<Long> laps = new ArrayList<>();
    private boolean running;
    private long startedAt;
    /** Zeit bis zum letzten Anhalten. */
    private long before;
    private long lapStart;

    boolean isRunning() {
        return running;
    }

    boolean isEmpty() {
        return !running && before == 0;
    }

    long time(long now) {
        return running ? before + now - startedAt : before;
    }

    long lapTime(long now) {
        return time(now) - lapStart;
    }

    void toggle(long now) {
        before = time(now);
        startedAt = now;
        running = !running;
    }

    void lap(long now) {
        laps.add(lapTime(now));
        lapStart = time(now);
    }

    void reset() {
        running = false;
        before = 0;
        lapStart = 0;
        laps.clear();
    }

    /** Kürzeste Runde oder -1. */
    int best() {
        int best = -1;
        for (int i = 0; i < laps.size(); i++) {
            if (best < 0 || laps.get(i) < laps.get(best)) {
                best = i;
            }
        }
        return best;
    }
}
