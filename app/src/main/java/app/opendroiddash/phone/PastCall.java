package app.opendroiddash.phone;

import java.util.ArrayList;
import java.util.List;

/** Eintrag der Anrufliste. */
final class PastCall {
    enum Kind { RECEIVED, DIALED, MISSED }

    final Kind kind;
    final String name;
    final String number;
    final long time;
    /** Wie oft hintereinander dieselbe Nummer dran war. */
    final int count;

    PastCall(Kind kind, String name, String number, long time, int count) {
        this.kind = kind;
        this.name = name;
        this.number = number;
        this.time = time;
        this.count = count;
    }

    /** Fasst gleiche Anrufe direkt hintereinander zusammen. */
    static List<PastCall> grouped(List<PastCall> calls) {
        List<PastCall> result = new ArrayList<>();
        for (PastCall call : calls) {
            PastCall last = result.isEmpty() ? null : result.get(result.size() - 1);
            if (last != null && last.kind == call.kind && Numbers.same(last.number, call.number)) {
                result.set(result.size() - 1,
                        new PastCall(last.kind, last.name, last.number, last.time, last.count + 1));
            } else {
                result.add(call);
            }
        }
        return result;
    }
}
