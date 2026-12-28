package app.opendroiddash.library;

import java.util.Random;

/** Reihenfolge der Titel mit Zufall und Wiederholung. Kennt nur Nummern, keine Dateien. */
final class Queue {
    enum Repeat {
        OFF, ALL, ONE;

        Repeat following() {
            return values()[(ordinal() + 1) % values().length];
        }
    }

    static final int END = -1;

    private final int[] order;
    private final Random random;
    private int at;
    private boolean shuffle;
    Repeat repeat = Repeat.OFF;

    Queue(int size, int start, boolean shuffle, Random random) {
        order = new int[size];
        this.random = random;
        for (int i = 0; i < size; i++) {
            order[i] = i;
        }
        at = start;
        if (shuffle) {
            setShuffle(true);
        }
    }

    int size() {
        return order.length;
    }

    int current() {
        return order[at];
    }

    boolean isShuffled() {
        return shuffle;
    }

    /** Der laufende Titel bleibt, gemischt wird alles andere. */
    void setShuffle(boolean shuffle) {
        int playing = current();
        this.shuffle = shuffle;
        for (int i = 0; i < order.length; i++) {
            order[i] = i;
        }
        at = playing;
        if (shuffle) {
            swap(0, playing);
            for (int i = order.length - 1; i > 1; i--) {
                swap(i, 1 + random.nextInt(i));
            }
            at = 0;
        }
    }

    boolean hasNext() {
        return at + 1 < order.length || repeat != Repeat.OFF;
    }

    /**
     * @param byUser true bei der Taste, false am Ende eines Titels
     * @return Nummer des nächsten Titels oder {@link #END}
     */
    int next(boolean byUser) {
        if (repeat == Repeat.ONE && !byUser) {
            return current();
        }
        if (!hasNext()) {
            return END;
        }
        at = (at + 1) % order.length;
        return current();
    }

    /** Vor dem ersten Titel geht es nur bei Wiederholung ans Ende. */
    int previous() {
        if (at > 0) {
            at--;
        } else if (repeat != Repeat.OFF) {
            at = order.length - 1;
        }
        return current();
    }

    void rewind() {
        at = 0;
    }

    private void swap(int a, int b) {
        int kept = order[a];
        order[a] = order[b];
        order[b] = kept;
    }
}
