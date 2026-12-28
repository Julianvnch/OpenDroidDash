package app.opendroiddash.phone;

import android.content.Intent;
import android.os.Parcel;
import android.os.Parcelable;
import android.os.SystemClock;

/** Laufendes Gespräch. */
final class Call {
    static final String ACTION = "android.bluetooth.headsetclient.profile.action.AG_CALL_CHANGED";
    private static final String EXTRA = "android.bluetooth.headsetclient.extra.CALL";

    enum State { DIALING, RINGING, ACTIVE, HELD }

    // Zustände aus Androids BluetoothHeadsetClientCall.
    private static final int ACTIVE = 0;
    private static final int HELD = 1;
    private static final int DIALING = 2;
    private static final int ALERTING = 3;
    private static final int INCOMING = 4;
    private static final int WAITING = 5;
    private static final int HELD_BY_RESPONSE = 6;

    final State state;
    final String number;
    /** Seit wann der Zustand gilt, nach {@link SystemClock#elapsedRealtime()}. */
    final long since;
    /** Nur aus dem eigenen Wählen erschlossen, das Radio hat noch nichts gemeldet. */
    final boolean guessed;

    Call(State state, String number, long since, boolean guessed) {
        this.state = state;
        this.number = number == null ? "" : number;
        this.since = since;
        this.guessed = guessed;
    }

    /**
     * Liest die Meldung von Android. Die Klasse des Gesprächs ist für Apps nicht vorgesehen, ihr
     * Inhalt lässt sich aber in der festen Reihenfolge lesen, in der sie sich selbst überträgt.
     *
     * @param before Gespräch bis eben oder null
     * @return null, wenn das Gespräch zu Ende ist
     */
    static Call read(Intent intent, Call before) {
        Parcel parcel = Parcel.obtain();
        try {
            Parcelable call = intent.getParcelableExtra(EXTRA);
            if (call == null) {
                return before;
            }
            call.writeToParcel(parcel, 0);
            parcel.setDataPosition(0);
            parcel.readParcelable(Call.class.getClassLoader()); // Handy
            parcel.readInt(); // Nummer des Gesprächs
            parcel.readString(); // Kennung
            State state = state(parcel.readInt());
            String number = parcel.readString();
            if (state == null) {
                return null;
            }
            boolean same = before != null && before.state == state;
            return new Call(state, number == null || number.isEmpty() ? before == null ? "" : before.number : number,
                    same ? before.since : SystemClock.elapsedRealtime(), false);
        } catch (RuntimeException e) {
            return before; // Andere Android-Version: Dann zählt nur, ob Ton läuft.
        } finally {
            parcel.recycle();
        }
    }

    static State state(int code) {
        switch (code) {
            case ACTIVE:
                return State.ACTIVE;
            case HELD:
            case HELD_BY_RESPONSE:
                return State.HELD;
            case DIALING:
            case ALERTING:
                return State.DIALING;
            case INCOMING:
            case WAITING:
                return State.RINGING;
            default:
                return null; // Beendet.
        }
    }
}
