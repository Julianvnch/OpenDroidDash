package app.opendroiddash.sport;

/**
 * Misst aus GPS-Werten die Zeit von 0 auf 50 und 100 km/h. Das GPS meldet nur etwa einmal je Sekunde, deshalb werden
 * Losfahren und Zielmarken zwischen den Werten berechnet. Ohne Android-Abhängigkeit, damit testbar.
 */
final class Sprint {
    enum State { WAITING, READY, RUNNING, DONE, ABORTED }

    static final float HALF = 50 / 3.6f;
    static final float FULL = 100 / 3.6f;

    /** GPS rauscht im Stand. */
    private static final float STANDING = 0.6f;
    /** Beim Schalten fällt das Tempo kaum, darunter wurde der Versuch abgebrochen. */
    private static final float DROP = 2.5f;
    private static final long MAX_GAP_MS = 3500;
    /** Manche Empfänger melden einen Punkt zweimal kurz nacheinander. */
    private static final long MIN_GAP_MS = 150;
    /** Schneller beschleunigt kaum ein Auto: Dann war es ein GPS-Sprung. */
    private static final float MAX_ACCELERATION = 9;

    State state = State.WAITING;
    /** Losfahren in GPS-Zeit, wird mit dem zweiten Wert genauer. */
    double startMs;
    /** Ergebnisse in Sekunden, 0 = noch nicht erreicht. */
    float half;
    float full;

    private long lastMs;
    private float last = -1;
    private long standingMs;
    private int moving;
    private float top;

    void add(long timeMs, float speed) {
        long passed = timeMs - lastMs;
        if (last >= 0 && passed < MIN_GAP_MS) {
            return;
        }
        boolean broken = last < 0 || passed > MAX_GAP_MS || (speed - last) / passed * 1000 > MAX_ACCELERATION;
        if (state == State.RUNNING && broken) {
            state = State.ABORTED;
        }
        if (speed < STANDING) {
            // Nach einem fertigen Versuch bleibt das Ergebnis stehen, bis wieder losgefahren wird.
            state = State.READY;
            standingMs = timeMs;
        } else if (state == State.READY && broken) {
            state = State.WAITING;
        } else if (state == State.READY) {
            state = State.RUNNING;
            half = 0;
            full = 0;
            moving = 0;
            top = 0;
        }
        if (state == State.RUNNING) {
            run(timeMs, speed);
        }
        last = speed;
        lastMs = timeMs;
    }

    private void run(long timeMs, float speed) {
        moving++;
        if (moving == 1) {
            startMs = (standingMs + timeMs) / 2.0;
        } else if (moving == 2 && speed > last) {
            // Die Beschleunigung zwischen den ersten beiden Werten zurückgerechnet bis zum Stillstand
            double back = last / (speed - last) * (timeMs - lastMs);
            startMs = Math.max(standingMs, lastMs - back);
        }
        top = Math.max(top, speed);
        if (speed < top - DROP) {
            state = State.ABORTED;
            return;
        }
        if (half == 0 && speed >= HALF) {
            half = secondsAt(HALF, timeMs, speed);
        }
        if (speed >= FULL) {
            full = secondsAt(FULL, timeMs, speed);
            state = State.DONE;
        }
    }

    private float secondsAt(float mark, long timeMs, float speed) {
        double part = (mark - last) / (speed - last);
        return (float) ((lastMs + part * (timeMs - lastMs) - startMs) / 1000);
    }
}
