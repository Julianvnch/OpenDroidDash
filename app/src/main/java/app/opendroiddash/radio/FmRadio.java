package app.opendroiddash.radio;

import android.annotation.SuppressLint;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.ServiceConnection;
import android.content.pm.PackageManager;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.IBinder;
import android.os.Looper;
import android.os.Parcel;
import android.os.RemoteException;
import android.util.Log;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Bedient das eingebaute UKW-Radio über den offenen Dienst der Hersteller-App "Funk". Diese muss
 * installiert bleiben. Schon das Verbinden schaltet das Radio hörbar ein, deshalb wird nie nur zum
 * Lesen verbunden. Methoden nur im UI-Thread aufrufen.
 */
public final class FmRadio {
    public static final String PACKAGE = "com.hcn.autoradio";

    /** Neuer Zustand, im UI-Thread. */
    public interface Listener {
        void onRadio();
    }

    public enum State { OFF, CONNECTING, ON, FAILED }

    private static final String TAG = "FmRadio";
    private static final String KEY_LAST = "last";
    private static final String SERVICE = PACKAGE + ".service.FMPlugService";
    private static final String DESCRIPTOR = PACKAGE + ".IRadioServiceAPI";
    // Nummern der Befehle in IRadioServiceAPI, aus der App Version V.1.0.2409121625. Siehe RadioVersion.
    private static final int NEXT_BAND = 5;
    /** Heißt beim Hersteller "SeekDown", sucht aber zur höheren Frequenz. */
    private static final int SEEK_HIGHER = 9;
    private static final int SEEK_LOWER = 10;
    private static final int TUNE = 14;
    private static final int GET_FREQUENCY = 18;
    private static final int IS_SCANNING = 21;
    private static final int IS_SEEKING = 22;
    private static final int PLAY_AUDIO = 25;
    /** UKW hat drei Speicherebenen, danach folgt Mittelwelle. */
    private static final int BANDS = 4;
    /** Nach einem Befehl braucht das Radio etwas, bis es die neue Frequenz nennt. */
    private static final long SETTLE_MS = 800;
    private static final long CONNECT_TIMEOUT_MS = 8000;

    @SuppressLint("StaticFieldLeak") // Hält nur den Application-Context.
    private static FmRadio instance;

    private final Context context;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final Runnable timeout = this::giveUpConnecting;
    /** Fremder Dienst: Hängt er, darf die Oberfläche nicht mithängen. */
    private Handler worker;
    private Connection connection;
    /** Zuhörer und wie oft sie die Frequenz brauchen. */
    private final Map<Listener, Long> listeners = new LinkedHashMap<>();
    private State state = State.OFF;
    private int frequency;
    private boolean seeking;

    private FmRadio(Context context) {
        this.context = context.getApplicationContext();
        frequency = Stations.prefs(this.context).getInt(KEY_LAST, 0);
    }

    public static FmRadio get(Context context) {
        if (instance == null) {
            instance = new FmRadio(context);
        }
        return instance;
    }

    /** true, wenn die eigene Radio-Seite diese App ersetzt. Unbekannte Fassungen öffnen sich selbst. */
    public static boolean replaces(Context context, ComponentName app) {
        return PACKAGE.equals(app.getPackageName()) && isKnown(context);
    }

    private static boolean isKnown(Context context) {
        try {
            return RadioVersion.isKnown(context.getPackageManager().getPackageInfo(PACKAGE, 0).versionName);
        } catch (PackageManager.NameNotFoundException e) {
            return false;
        }
    }

    public State state() {
        return state;
    }

    /** In kHz, 0 solange unbekannt. Ist das Radio aus, der zuletzt gehörte Sender. */
    public int frequency() {
        return frequency;
    }

    boolean isSeeking() {
        return seeking;
    }

    /** @param everyMs so oft wird die Frequenz abgefragt, solange der Zuhörer angemeldet ist */
    public void addListener(Listener listener, long everyMs) {
        listeners.put(listener, everyMs);
        if (connection != null) {
            connection.poll(0);
        }
    }

    /** Das Radio spielt weiter, auch wenn niemand mehr zusieht. */
    public void removeListener(Listener listener) {
        listeners.remove(listener);
    }

    /** Springt zum nächsten gespeicherten Sender; ohne gespeicherte Sender läuft der Suchlauf. */
    public void skip(boolean up) {
        Station next = Stations.next(Stations.load(context), frequency, up);
        if (next == null) {
            seek(up);
        } else {
            tune(next.khz);
        }
    }

    /** Schaltet ein oder holt den Ton zurück, wenn inzwischen eine andere App gespielt hat. */
    void turnOn() {
        if (state == State.ON) {
            connection.send(PLAY_AUDIO, null);
            return;
        }
        if (state == State.CONNECTING) {
            return;
        }
        if (!isKnown(context)) {
            disconnect(State.FAILED); // Falsche Nummern lösen beim Radio andere Befehle aus.
            return;
        }
        if (worker == null) {
            HandlerThread thread = new HandlerThread(TAG);
            thread.start();
            worker = new Handler(thread.getLooper());
        }
        connection = new Connection();
        state = State.CONNECTING;
        boolean found = false;
        try {
            found = context.bindService(intent(), connection, Context.BIND_AUTO_CREATE);
        } catch (SecurityException e) {
            Log.w(TAG, "Verbindung abgelehnt", e);
        }
        if (!found) {
            disconnect(State.FAILED);
            return;
        }
        main.postDelayed(timeout, CONNECT_TIMEOUT_MS);
        changed();
    }

    public void turnOff() {
        disconnect(State.OFF);
    }

    void tune(int khz) {
        if (state == State.ON && Frequency.isFm(khz)) {
            frequency = khz;
            seeking = false;
            remember();
            changed();
            connection.send(TUNE, khz);
        }
    }

    void seek(boolean up) {
        if (state == State.ON) {
            seeking = true;
            changed();
            connection.send(up ? SEEK_HIGHER : SEEK_LOWER, null);
        }
    }

    /**
     * Zusätzlich gestartet, damit das Radio weiterspielt, falls Android OpenDroidDash beendet. Erst nach
     * dem Verbinden, denn einen Dienst im Hintergrund darf seit Android 8 niemand starten.
     */
    private void keepRunning() {
        try {
            context.startService(intent());
        } catch (RuntimeException e) {
            Log.w(TAG, "Start abgelehnt", e);
        }
    }

    private void giveUpConnecting() {
        if (state == State.CONNECTING) {
            disconnect(State.FAILED);
        }
    }

    private void disconnect(State now) {
        main.removeCallbacks(timeout);
        if (connection != null) {
            connection.closed = true;
            try {
                context.unbindService(connection);
            } catch (IllegalArgumentException e) {
                // War noch nicht verbunden.
            }
            connection = null;
            try {
                context.stopService(intent());
            } catch (RuntimeException e) {
                Log.w(TAG, "Stopp abgelehnt", e);
            }
        }
        state = now;
        seeking = false;
        changed();
    }

    private void changed() {
        for (Listener listener : new ArrayList<>(listeners.keySet())) {
            listener.onRadio();
        }
    }

    private void remember() {
        if (!seeking && Frequency.isFm(frequency)) {
            Stations.prefs(context).edit().putInt(KEY_LAST, frequency).apply();
        }
    }

    private static Intent intent() {
        return new Intent().setClassName(PACKAGE, SERVICE);
    }

    private final class Connection implements ServiceConnection {
        private final Runnable poll = this::read;
        /** Zählt Befehle, damit eine ältere Abfrage die neue Frequenz nicht zurücksetzt. */
        private volatile int commands;
        private volatile IBinder binder;
        private volatile boolean closed;

        @Override
        public void onServiceConnected(ComponentName name, IBinder service) {
            if (closed) {
                return;
            }
            main.removeCallbacks(timeout);
            binder = service;
            state = State.ON;
            keepRunning();
            send(PLAY_AUDIO, null);
            changed();
        }

        /** Dienst abgestürzt: Android startet ihn neu und verbindet wieder. */
        @Override
        public void onServiceDisconnected(ComponentName name) {
            if (closed) {
                return;
            }
            binder = null;
            state = State.CONNECTING;
            main.postDelayed(timeout, CONNECT_TIMEOUT_MS);
            changed();
        }

        @Override
        public void onBindingDied(ComponentName name) {
            if (!closed) {
                disconnect(State.FAILED); // Etwa nach einem Update der Funk-App.
            }
        }

        void send(int command, Integer value) {
            commands++;
            worker.post(() -> {
                try {
                    if (command == TUNE) {
                        switchToFm();
                    }
                    call(command, value);
                } catch (RemoteException | RuntimeException e) {
                    Log.w(TAG, "Befehl " + command, e);
                }
            });
            poll(SETTLE_MS);
        }

        void poll(long delay) {
            worker.removeCallbacks(poll);
            worker.postDelayed(poll, delay);
        }

        private void read() {
            if (binder == null) {
                return; // Sobald die Verbindung steht, geht es von selbst weiter.
            }
            int khz = 0;
            boolean busy = false;
            int asked = commands;
            try {
                khz = call(GET_FREQUENCY, null);
                busy = call(IS_SEEKING, null) != 0 || call(IS_SCANNING, null) != 0;
            } catch (RemoteException | RuntimeException e) {
                Log.w(TAG, "Abfrage", e);
            }
            int found = khz;
            boolean searching = busy;
            main.post(() -> show(asked, found, searching));
        }

        private void show(int asked, int khz, boolean searching) {
            if (closed || asked != commands) {
                return; // Nach einem neuen Befehl ist die nächste Abfrage schon geplant.
            }
            if (khz > 0 && (khz != frequency || searching != seeking)) {
                frequency = khz;
                seeking = searching;
                remember();
                changed();
            }
            if (!listeners.isEmpty()) {
                poll(Collections.min(listeners.values()));
            }
        }

        /** Speicherplätze sind UKW-Sender; auf Mittelwelle nähme der Dienst sie nicht an. */
        private void switchToFm() throws RemoteException {
            for (int i = 0; i < BANDS && !Frequency.isFm(call(GET_FREQUENCY, null)); i++) {
                call(NEXT_BAND, null);
            }
        }

        private int call(int command, Integer value) throws RemoteException {
            IBinder target = binder;
            if (target == null) {
                throw new RemoteException("nicht verbunden");
            }
            Parcel data = Parcel.obtain();
            Parcel reply = Parcel.obtain();
            try {
                data.writeInterfaceToken(DESCRIPTOR);
                if (value != null) {
                    data.writeInt(value);
                }
                target.transact(command, data, reply, 0);
                reply.readException();
                return reply.dataAvail() > 0 ? reply.readInt() : 0;
            } finally {
                data.recycle();
                reply.recycle();
            }
        }
    }
}
