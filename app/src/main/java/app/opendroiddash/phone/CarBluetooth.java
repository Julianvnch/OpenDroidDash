package app.opendroiddash.phone;

import android.annotation.SuppressLint;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.content.pm.ServiceInfo;
import android.media.AudioManager;
import android.os.Binder;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.Looper;
import android.os.Parcel;
import android.os.RemoteException;
import android.os.SystemClock;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Bedient das Bluetooth des Radios über den Dienst des Herstellers. Die Original-App bleibt
 * installiert und unverändert. Verbunden ist OpenDroidDash nur, solange Telefon oder Startseite offen sind; Gespräche
 * und Musik laufen im Dienst weiter. Alle Seiten teilen sich eine Verbindung: Sonst könnte das Abmelden der einen
 * beim Seitenwechsel die Meldungen für die andere beenden. Methoden nur im UI-Thread aufrufen.
 */
final class CarBluetooth {
    /** Bluetooth-App des Radios, die OpenDroidDash ersetzt. */
    static final String APP = "com.autochips.bluetooth";

    /** Neuer Zustand, im UI-Thread. */
    interface Listener {
        void onBluetooth();
    }

    enum State { CONNECTING, ON, FAILED }

    /** Alles, was der Dienst über sich und das Handy sagt. */
    static final class Status {
        boolean enabled = true;
        String name = "";
        String pin = "";
        List<BtDevice> paired = Collections.emptyList();
        /** Verbundenes Handy oder null. */
        BtDevice phone;
        boolean autoConnect;
        boolean autoAnswer;
        boolean searching;
        /** Der Ton eines Gesprächs läuft über das Radio. */
        boolean talking;

        /** Alles in einer Zeile, um Änderungen zu erkennen. */
        String summary() {
            StringBuilder text = new StringBuilder().append(enabled).append(autoConnect).append(autoAnswer)
                    .append(searching).append(talking).append(name).append('|').append(pin);
            for (BtDevice device : paired) {
                text.append('|').append(device.address).append(device.name);
            }
            return text.append('>').append(phone == null ? "" : phone.address + phone.name).toString();
        }
    }

    /** Was das Handy über Bluetooth spielt. */
    static final class Music {
        String title = "";
        String artist = "";
        String album = "";
        boolean playing;
        long position;
        long duration;
        long updated;

        /** Das Handy meldet die Stelle nur ab und zu, dazwischen wird gerechnet. */
        long positionNow() {
            long now = playing && updated > 0 ? position + SystemClock.elapsedRealtime() - updated : position;
            return Math.max(0, duration > 0 ? Math.min(now, duration) : now);
        }
    }

    private static final String ADAPTER = "BluetoothAdapterManagerService";
    private static final String CALLS = "BluetoothHfpclientService";
    private static final String MUSIC = "BluetoothMusicService";

    // Nummern der Befehle, aus der Bluetooth-App Version 1.1.20231103.
    private static final int SET_ENABLED = 1;
    private static final int IS_ENABLED = 2;
    private static final int GET_NAME = 4;
    private static final int GET_PIN = 6;
    private static final int GET_PAIRED = 9;
    private static final int GET_CONNECTED = 10;
    private static final int CONNECT = 11;
    private static final int DISCONNECT = 12;
    private static final int PAIR = 14;
    private static final int UNPAIR = 15;
    private static final int SET_AUTO_ANSWER = 19;
    private static final int IS_AUTO_ANSWER = 20;
    private static final int SET_AUTO_CONNECT = 21;
    private static final int IS_AUTO_CONNECT = 22;
    private static final int START_SEARCH = 25;
    private static final int STOP_SEARCH = 26;
    private static final int IS_SEARCHING = 27;
    private static final int IS_BOOK_CONNECTED = 28;
    private static final int CONNECT_BOOK = 29;
    private static final int DOWNLOAD = 31;
    private static final int ADD_CALLBACK = 35;
    private static final int REMOVE_CALLBACK = 36;

    private static final int IS_TALKING = 1;
    private static final int DIAL = 2;
    private static final int SEND_TONE = 3;
    private static final int ACCEPT = 4;
    private static final int HANG_UP = 5;
    private static final int SWITCH_AUDIO = 6;

    private static final int MUSIC_COMMAND = 5;
    private static final int REQUEST_SOUND = 6;
    private static final int REGISTER_CLIENT = 8;
    private static final int ADD_MUSIC_CALLBACK = 10;
    private static final int REMOVE_MUSIC_CALLBACK = 11;
    private static final int GET_TITLE = 12;

    static final int MUSIC_PLAY = 0;
    static final int MUSIC_PAUSE = 1;
    static final int MUSIC_NEXT = 4;
    static final int MUSIC_PREVIOUS = 5;

    static final int DOWNLOAD_CONTACTS = 2;
    static final int DOWNLOAD_CALLS = 6;

    /** Spielzustand "läuft" wie in Androids PlaybackState. */
    private static final int PLAYING = 3;
    static final long FAST_POLL_MS = 2000;
    /** Titel und Gespräche meldet der Dienst von selbst, das genügt für die Startseite. */
    static final long SLOW_POLL_MS = 15000;
    private static final long CONNECT_TIMEOUT_MS = 8000;
    /** So lange gilt ein gewählter Anruf ohne Rückmeldung des Radios. */
    private static final long DIAL_TIMEOUT_MS = 15000;

    private static final long PLAY_STATE_FRESH_MS = 1000;

    private static CarBluetooth shared;

    private final Context context;
    /** Offene Seiten und wie oft sie den Zustand brauchen. */
    private final Map<Listener, Long> listeners = new LinkedHashMap<>();
    private final Handler main = new Handler(Looper.getMainLooper());
    /** Je Verbindung neu, damit ein verspätetes Trennen nicht die nächste trifft. */
    private BtLink adapter;
    private BtLink calls;
    private BtLink music;
    private final Binder adapterCallback = new AdapterCallback();
    private final Binder musicCallback = new MusicCallback();
    /** Daran erkennt der Dienst, ob OpenDroidDash noch läuft. Muss so lange leben wie die App. */
    private static final Binder CLIENT = new Binder();
    private final Runnable timeout = this::giveUp;
    private final Runnable poll = this::poll;
    private final BroadcastReceiver receiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            if (Call.ACTION.equals(intent.getAction())) {
                call = Call.read(intent, call);
                changed();
            }
            refresh();
        }
    };

    /** Fremder Dienst: Hängt er, darf die Oberfläche nicht mithängen. */
    private HandlerThread thread;
    private Handler worker;
    private State state = State.CONNECTING;
    private Status status = new Status();
    private Music track = new Music();
    private long playStateAt;
    /** Beim letzten Trennen lief die Musik. */
    private boolean playedLast;
    private Call call;
    private final List<BtDevice> found = new ArrayList<>();
    /** Adresse des Geräts, mit dem gerade etwas geschieht, oder null. */
    private String busy;
    /** Zustand, den die Seite zuletzt gezeigt hat. */
    private String shown = "";
    private boolean registered;
    private boolean musicRegistered;

    private CarBluetooth(Context context) {
        this.context = context.getApplicationContext();
    }

    static CarBluetooth get(Context context) {
        if (shared == null) {
            shared = new CarBluetooth(context);
        }
        return shared;
    }

    /** @param pollMs Abstand der Nachfragen; der kürzeste aller offenen Seiten gilt */
    void open(Listener listener, long pollMs) {
        boolean first = listeners.isEmpty();
        listeners.put(listener, pollMs);
        if (first) {
            start();
        } else {
            listener.onBluetooth();
            main.removeCallbacks(poll);
            poll();
        }
    }

    void close(Listener listener) {
        if (listeners.remove(listener) != null && listeners.isEmpty()) {
            stop();
        }
    }

    /** Beendet eine Suche, deren Seite geschlossen wird. */
    void endSearch() {
        if (status.searching && listeners.size() > 1) {
            search(false); // Sonst übernimmt das stop().
        }
    }

    /** true, wenn das Radio den Dienst hat und er für andere Apps offen ist. */
    static boolean isAvailable(Context context) {
        try {
            ComponentName name = BtLink.intent(ADAPTER).getComponent();
            ServiceInfo service = context.getPackageManager().getServiceInfo(name, 0);
            return service.exported && (service.permission == null || context.getPackageManager()
                    .checkPermission(service.permission, context.getPackageName()) == PackageManager.PERMISSION_GRANTED);
        } catch (PackageManager.NameNotFoundException e) {
            return false;
        }
    }

    State state() {
        return state;
    }

    Status status() {
        return status;
    }

    Music music() {
        return track;
    }

    /** Laufendes Gespräch oder null. */
    Call call() {
        return call;
    }

    /** Neu gefundene Geräte, die noch nicht gekoppelt sind. */
    List<BtDevice> found() {
        return found;
    }

    boolean isPaired(BtDevice device) {
        for (BtDevice paired : status.paired) {
            if (paired.is(device)) {
                return true;
            }
        }
        return false;
    }

    boolean isBusy(BtDevice device) {
        return device.address.equals(busy);
    }

    @SuppressLint("UnspecifiedRegisterReceiverFlag") // Meldungen kommen vom System, targetSdk 31.
    private void start() {
        // Was inzwischen geschah, meldet niemand; ohne Ton läuft jedenfalls nichts mehr.
        track.playing = playedLast && ((AudioManager) context.getSystemService(Context.AUDIO_SERVICE)).isMusicActive();
        thread = new HandlerThread("CarBluetooth");
        thread.start();
        worker = new Handler(thread.getLooper());
        state = State.CONNECTING;
        IntentFilter filter = new IntentFilter(Call.ACTION);
        filter.addAction("android.bluetooth.headsetclient.profile.action.CONNECTION_STATE_CHANGED");
        filter.addAction("android.bluetooth.adapter.action.STATE_CHANGED");
        context.registerReceiver(receiver, filter);
        adapter = new BtLink(ADAPTER, this::onLink);
        calls = new BtLink(CALLS, this::onLink);
        music = new BtLink(MUSIC, this::onLink);
        boolean bound = adapter.bind(context);
        calls.bind(context);
        music.bind(context);
        if (bound) {
            main.postDelayed(timeout, CONNECT_TIMEOUT_MS);
        } else {
            state = State.FAILED;
        }
        changed();
        main.postDelayed(poll, Collections.min(listeners.values()));
    }

    private void stop() {
        main.removeCallbacksAndMessages(null);
        context.unregisterReceiver(receiver);
        Handler last = worker;
        HandlerThread old = thread;
        boolean search = status.searching;
        status.searching = false;
        playedLast = track.playing;
        track.playing = false;
        last.removeCallbacksAndMessages(null);
        BtLink oldAdapter = adapter;
        BtLink oldCalls = calls;
        BtLink oldMusic = music;
        last.post(() -> {
            if (search) {
                oldAdapter.send(STOP_SEARCH);
            }
            oldAdapter.send(REMOVE_CALLBACK, adapterCallback);
            oldMusic.send(REMOVE_MUSIC_CALLBACK, musicCallback);
            oldAdapter.unbind(context);
            oldCalls.unbind(context);
            oldMusic.unbind(context);
        });
        old.quitSafely();
        registered = false;
        musicRegistered = false;
        call = null;
        busy = null;
        found.clear();
    }

    /** Einer der Dienste ist da oder weggebrochen. */
    private void onLink() {
        if (adapter.isReady()) {
            main.removeCallbacks(timeout);
            state = State.ON;
            if (!registered) {
                registered = true;
                send(adapter, ADD_CALLBACK, adapterCallback);
            }
        } else {
            registered = false;
        }
        if (music.isReady() && !musicRegistered) {
            musicRegistered = true;
            send(music, ADD_MUSIC_CALLBACK, musicCallback);
            readTitle();
        } else if (!music.isReady()) {
            musicRegistered = false;
        }
        refresh();
        changed();
    }

    private void giveUp() {
        state = State.FAILED;
        changed();
    }

    private void changed() {
        shown = status.summary();
        for (Listener listener : new ArrayList<>(listeners.keySet())) {
            listener.onBluetooth();
        }
    }

    private void poll() {
        refresh();
        main.postDelayed(poll, Collections.min(listeners.values()));
    }

    /** Liest alles neu. */
    private void refresh() {
        Handler target = worker;
        target.post(() -> {
            if (!adapter.isReady()) {
                return;
            }
            Status now = new Status();
            now.enabled = adapter.call(IS_ENABLED, BtLink.BOOLEAN, true);
            now.name = adapter.call(GET_NAME, BtLink.STRING, "");
            now.pin = adapter.call(GET_PIN, BtLink.STRING, "");
            now.paired = adapter.call(GET_PAIRED, BtDevice::readList, Collections.<BtDevice>emptyList());
            now.phone = adapter.call(GET_CONNECTED, BtDevice::readOptional, null);
            if (now.phone != null && now.phone.address.isEmpty()) {
                now.phone = null;
            }
            now.autoConnect = adapter.call(IS_AUTO_CONNECT, BtLink.BOOLEAN, false);
            now.autoAnswer = adapter.call(IS_AUTO_ANSWER, BtLink.BOOLEAN, false);
            now.searching = adapter.call(IS_SEARCHING, BtLink.BOOLEAN, false);
            now.talking = calls.call(IS_TALKING, BtLink.BOOLEAN, false);
            main.post(() -> {
                if (worker == target) {
                    show(now);
                }
            });
        });
    }

    private void show(Status now) {
        boolean ended = status.talking && !now.talking;
        Call before = call;
        String busyBefore = busy;
        status = now;
        if (now.talking && call == null) {
            call = new Call(Call.State.ACTIVE, "", SystemClock.elapsedRealtime(), true);
        } else if (call != null && call.guessed) {
            // Ohne Meldungen des Radios zählt nur der Ton.
            if (now.talking && call.state != Call.State.ACTIVE) {
                call = new Call(Call.State.ACTIVE, call.number, SystemClock.elapsedRealtime(), true);
            } else if (ended || !now.talking && SystemClock.elapsedRealtime() - call.since > DIAL_TIMEOUT_MS) {
                call = null;
            }
        }
        if (now.phone != null && now.phone.address.equals(busy)) {
            busy = null;
        }
        // Die Abfrage läuft alle zwei Sekunden; ohne Neues bleibt die Seite unberührt, auch unter dem Finger.
        String summary = now.summary();
        if (!summary.equals(shown) || call != before || busy != busyBefore) {
            changed();
        }
    }

    private void send(BtLink link, int command, Object... values) {
        worker.post(() -> link.send(command, values));
    }

    private void sendAndRefresh(BtLink link, int command, Object... values) {
        send(link, command, values);
        refresh();
        main.postDelayed(this::refresh, 700);
    }

    void setEnabled(boolean enabled) {
        status.enabled = enabled;
        sendAndRefresh(adapter, SET_ENABLED, enabled);
    }

    void setAutoConnect(boolean on) {
        status.autoConnect = on;
        sendAndRefresh(adapter, SET_AUTO_CONNECT, on);
    }

    void setAutoAnswer(boolean on) {
        status.autoAnswer = on;
        sendAndRefresh(adapter, SET_AUTO_ANSWER, on);
    }

    void search(boolean on) {
        if (on) {
            found.clear();
        }
        status.searching = on;
        sendAndRefresh(adapter, on ? START_SEARCH : STOP_SEARCH);
        changed();
    }

    void connect(BtDevice device) {
        if (status.phone != null && !device.is(status.phone)) {
            send(adapter, DISCONNECT, status.phone.address);
        }
        start(device, CONNECT);
    }

    void disconnect(BtDevice device) {
        start(device, DISCONNECT);
    }

    void pair(BtDevice device) {
        send(adapter, STOP_SEARCH); // Während der Suche klappt das Koppeln oft nicht.
        start(device, PAIR);
    }

    void unpair(BtDevice device) {
        start(device, UNPAIR);
    }

    /** Die Rückmeldung kommt über {@link AdapterCallback}, spätestens nach zwanzig Sekunden gilt es als beendet. */
    private void start(BtDevice device, int command) {
        busy = device.address;
        main.postDelayed(() -> finished(device.address), 20000);
        sendAndRefresh(adapter, command, device.address);
        changed();
    }

    private void finished(String address) {
        if (address.equals(busy)) {
            busy = null;
            changed();
        }
    }

    void dial(String number) {
        call = new Call(Call.State.DIALING, number, SystemClock.elapsedRealtime(), true);
        send(calls, DIAL, number);
        changed();
    }

    /** Ton einer Taste während des Gesprächs, etwa für Telefonmenüs. */
    void sendTone(char key) {
        send(calls, SEND_TONE, (int) key);
    }

    void accept() {
        send(calls, ACCEPT, 0);
    }

    void hangUp() {
        send(calls, HANG_UP);
        call = null;
        status.talking = false;
        main.postDelayed(this::refresh, 1500);
        changed();
    }

    /** Wechselt zwischen Radio und Handy. */
    void switchAudio() {
        sendAndRefresh(calls, SWITCH_AUDIO);
    }

    /** @param what {@link #DOWNLOAD_CONTACTS} oder {@link #DOWNLOAD_CALLS} */
    void download(int what) {
        worker.post(() -> {
            if (!adapter.call(IS_BOOK_CONNECTED, BtLink.BOOLEAN, false)) {
                adapter.send(CONNECT_BOOK);
                SystemClock.sleep(1500); // Erst mit stehender Verbindung nimmt der Dienst den Auftrag an.
            }
            adapter.call(DOWNLOAD, BtLink.BOOLEAN, false, what);
        });
    }

    /** Holt den Ton des Handys auf die Lautsprecher. */
    void takeSound() {
        send(music, REGISTER_CLIENT, CLIENT);
        send(music, REQUEST_SOUND);
    }

    void control(int command) {
        send(music, MUSIC_COMMAND, command);
        if (command == MUSIC_PLAY || command == MUSIC_PAUSE) {
            track.position = track.positionNow();
            track.updated = SystemClock.elapsedRealtime();
            track.playing = command == MUSIC_PLAY;
            changed();
        }
    }

    private void readTitle() {
        worker.post(() -> {
            String[] texts = music.call(GET_TITLE, Parcel::createStringArray, new String[0]);
            if (texts.length >= 3) {
                main.post(() -> showTitle(texts[0], texts[1], texts[2]));
            }
        });
    }

    private void showTitle(String title, String artist, String album) {
        Music now = new Music();
        now.title = text(title);
        now.artist = text(artist);
        now.album = text(album);
        now.playing = track.playing;
        // Zum neuen Titel kann die Spielzeit schon vorher eingetroffen sein.
        boolean fresh = SystemClock.elapsedRealtime() - playStateAt < PLAY_STATE_FRESH_MS;
        if (fresh || now.title.equals(track.title) && now.artist.equals(track.artist)) {
            now.position = track.position;
            now.duration = track.duration;
            now.updated = track.updated;
        }
        track = now;
        changed();
    }

    private static String text(String text) {
        return text == null ? "" : text.trim();
    }

    private static final int FOUND = 3;
    private static final int RENAMED = 4;
    private static final int PAIRED = 5;
    private static final int CONNECTION = 6;
    private static final int NOT_PAIRED = 10;
    private static final int IS_PAIRED = 12;
    private static final int CONNECTED = 2;
    private static final int DISCONNECTED = 0;

    /** Meldungen über Geräte und Suche ("IAdapterCallback"). Kommt nicht im UI-Thread an. */
    private final class AdapterCallback extends Binder {
        @Override
        protected boolean onTransact(int code, Parcel data, Parcel reply, int flags) throws RemoteException {
            if (code < 1 || code > CONNECTION) {
                return super.onTransact(code, data, reply, flags);
            }
            data.enforceInterface(BtLink.descriptor("AdapterCallback"));
            BtDevice device = code < FOUND ? null : BtDevice.readOptional(data);
            int value = code == FOUND || code == RENAMED ? 0 : data.readInt();
            main.post(() -> {
                if (device != null) {
                    onDevice(code, device, value);
                }
                refresh();
            });
            return true;
        }
    }

    private void onDevice(int code, BtDevice device, int value) {
        if (code == FOUND || code == RENAMED) {
            remember(device);
        } else if (code == PAIRED && value == IS_PAIRED) {
            // Frisch gekoppelt: gleich verbinden, wie man es vom Handy kennt.
            forget(device);
            if (status.phone == null) {
                start(device, CONNECT);
            }
        } else if (code == PAIRED && value == NOT_PAIRED || code == CONNECTION && (value == CONNECTED || value == DISCONNECTED)) {
            finished(device.address);
        }
    }

    private void forget(BtDevice device) {
        for (int i = found.size() - 1; i >= 0; i--) {
            if (device.is(found.get(i))) {
                found.remove(i);
            }
        }
    }

    private void remember(BtDevice device) {
        for (int i = 0; i < found.size(); i++) {
            if (device.is(found.get(i))) {
                found.set(i, device);
                changed();
                return;
            }
        }
        found.add(device);
        changed();
    }

    /** Meldungen über Titel und Wiedergabe ("IMusicCallback"). Kommt nicht im UI-Thread an. */
    private final class MusicCallback extends Binder {
        private static final int TITLE = 3;
        private static final int PLAY_STATE = 4;

        @Override
        protected boolean onTransact(int code, Parcel data, Parcel reply, int flags) throws RemoteException {
            if (code < 1 || code > PLAY_STATE) {
                return super.onTransact(code, data, reply, flags);
            }
            data.enforceInterface(BtLink.descriptor("MusicCallback"));
            if (code == TITLE) {
                String title = data.readString();
                String artist = data.readString();
                String album = data.readString();
                main.post(() -> showTitle(title, artist, album));
            } else if (code == PLAY_STATE && data.readInt() != 0) {
                boolean playing = data.readInt() == PLAYING;
                long position = data.readLong();
                long duration = data.readLong();
                data.readFloat(); // Geschwindigkeit
                long updated = data.readLong();
                main.post(() -> {
                    playStateAt = SystemClock.elapsedRealtime();
                    track.playing = playing;
                    track.position = position;
                    track.duration = duration;
                    track.updated = updated;
                    changed();
                });
            }
            if (reply != null) {
                reply.writeNoException(); // Auf den Spielzustand wartet der Dienst.
            }
            return true;
        }
    }
}
