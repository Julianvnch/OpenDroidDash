package app.opendroiddash.sound;

import android.content.Context;
import android.content.SharedPreferences;
import android.media.audiofx.Equalizer;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.Looper;
import android.util.Log;

import java.util.concurrent.ExecutionException;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/**
 * Equalizer mit den Mitteln von Android. Er liegt auf dem gesamten Ton des Geräts oder nur auf der eigenen Musik.
 * Ausgeschaltet gibt er alles frei, dann klingt das Radio wie ohne OpenDroidDash.
 */
public final class Sound {
    /** Nummer für den gesamten Ton. Die Klang-App des Herstellers nutzt dieselbe. */
    private static final int ALL = 0;
    private static final int NONE = -1;
    /** Vor anderen Apps, die denselben Equalizer mit 0 öffnen. */
    private static final int PRIORITY = 1;
    /** Direkt nach dem Einschalten des Radios ist der Ton manchmal noch nicht bereit. */
    private static final int RETRIES = 5;
    private static final long RETRY_MS = 3000;
    private static final long DESCRIBE_MS = 2000;

    private static Sound instance;

    private final SharedPreferences prefs;
    private final Handler handler;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final Runnable apply = this::apply;
    private volatile boolean enabled;
    private volatile boolean everything;
    private volatile Preset preset;
    private volatile float[] own;
    private volatile int musicSession = NONE;
    private volatile boolean failed;
    private Runnable listener;

    // Nur im eigenen Thread.
    private Equalizer equalizer;
    private int attachedTo = NONE;
    /** Pegel, die vorher eingestellt waren, etwa von der Klang-App des Herstellers. */
    private short[] before;
    private int attempts;

    private Sound(Context context) {
        prefs = context.getSharedPreferences("sound", Context.MODE_PRIVATE);
        enabled = prefs.getBoolean("enabled", false);
        everything = prefs.getBoolean("everything", true);
        preset = Preset.of(prefs.getString("preset", null));
        own = Curve.read(prefs.getString("own", null));
        HandlerThread thread = new HandlerThread("klang");
        thread.start();
        handler = new Handler(thread.getLooper());
    }

    public static synchronized Sound get(Context context) {
        if (instance == null) {
            instance = new Sound(context.getApplicationContext());
        }
        return instance;
    }

    /** Stellt den gespeicherten Klang her, auch wenn Android den Ton inzwischen neu gestartet hat. */
    public void refresh() {
        if (enabled) {
            schedule();
        }
    }

    /** @param session Nummer des eigenen Musikplayers */
    public void setMusicSession(int session) {
        musicSession = session;
        refresh();
    }

    public void clearMusicSession() {
        setMusicSession(NONE);
    }

    boolean isEnabled() {
        return enabled;
    }

    boolean isEverything() {
        return everything;
    }

    Preset preset() {
        return preset;
    }

    float[] gains() {
        return preset == Preset.OWN ? own.clone() : preset.gains();
    }

    boolean hasFailed() {
        return enabled && failed;
    }

    /** @param listener läuft im UI-Thread, wenn sich {@link #hasFailed()} ändert, oder null */
    void setListener(Runnable listener) {
        this.listener = listener;
    }

    void setEnabled(boolean enabled) {
        this.enabled = enabled;
        prefs.edit().putBoolean("enabled", enabled).apply();
        schedule();
    }

    void setEverything(boolean everything) {
        this.everything = everything;
        prefs.edit().putBoolean("everything", everything).apply();
        schedule();
    }

    void choose(Preset preset) {
        this.preset = preset;
        prefs.edit().putString("preset", preset.name()).apply();
        setEnabled(true);
    }

    /** @param done false, solange der Finger noch zieht */
    void setOwn(float[] gains, boolean done) {
        own = gains.clone();
        preset = Preset.OWN;
        enabled = true;
        if (done) {
            prefs.edit().putString("own", Curve.write(gains)).putString("preset", preset.name())
                    .putBoolean("enabled", true).apply();
        }
        schedule();
    }

    private void schedule() {
        handler.removeCallbacks(apply);
        handler.post(() -> attempts = 0);
        handler.post(apply);
    }

    private void apply() {
        int target = !enabled ? NONE : everything ? ALL : musicSession;
        if (target != attachedTo) {
            release();
        }
        if (target == NONE) {
            report(false);
            return;
        }
        // Ist der bisherige Equalizer tot, etwa nach einem Neustart des Tons, hilft ein neuer.
        boolean ok = equalizer != null && set() || open(target) && set();
        if (!ok) {
            release();
            if (++attempts <= RETRIES) {
                handler.postDelayed(apply, RETRY_MS);
            }
        }
        report(!ok);
    }

    private boolean open(int session) {
        drop();
        try {
            equalizer = new Equalizer(PRIORITY, session);
            attachedTo = session;
            before = new short[equalizer.getNumberOfBands()];
            for (short band = 0; band < before.length; band++) {
                before[band] = equalizer.getBandLevel(band);
            }
            return true;
        } catch (RuntimeException e) { // Kein Equalizer in dieser Firmware oder Ton gerade nicht bereit.
            Log.w("OpenDroidDash", "Equalizer nicht verfügbar", e);
            return false;
        }
    }

    private boolean set() {
        float[] gains = gains();
        try {
            short[] range = equalizer.getBandLevelRange();
            for (short band = 0; band < equalizer.getNumberOfBands(); band++) {
                float gain = Curve.at(gains, Curve.position(equalizer.getCenterFreq(band) / 1000f));
                equalizer.setBandLevel(band,
                        (short) Math.max(range[0], Math.min(range[1], Math.round(gain * 100))));
            }
            return equalizer.setEnabled(true) == Equalizer.SUCCESS;
        } catch (RuntimeException e) {
            Log.w("OpenDroidDash", "Equalizer reagiert nicht", e);
            return false;
        }
    }

    /** Stellt den Klang von vorher wieder her und gibt den Equalizer frei. */
    private void release() {
        if (equalizer != null && before != null) {
            try {
                for (short band = 0; band < before.length; band++) {
                    equalizer.setBandLevel(band, before[band]);
                }
                equalizer.setEnabled(false);
            } catch (RuntimeException e) {
                Log.w("OpenDroidDash", "Equalizer war schon beendet", e);
            }
        }
        drop();
    }

    private void drop() {
        if (equalizer != null) {
            equalizer.release();
        }
        equalizer = null;
        before = null;
        attachedTo = NONE;
    }

    private void report(boolean now) {
        if (failed != now) {
            failed = now;
            main.post(() -> {
                if (listener != null) {
                    listener.run();
                }
            });
        }
    }

    /** Für den Diagnosebericht. Nicht im UI-Thread aufrufen. */
    public String describe() {
        String state = !enabled ? "off" : failed ? "on, no response" : everything ? "on, all sound" : "on, own music only";
        FutureTask<String> device = new FutureTask<>(this::describeDevice);
        handler.post(device);
        try {
            return state + ", " + device.get(DESCRIBE_MS, TimeUnit.MILLISECONDS);
        } catch (ExecutionException | TimeoutException e) {
            return state + ", device does not answer";
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return state;
        }
    }

    /** Fragt den eigenen Equalizer, sonst kurz einen neuen: Neuere Android-Versionen antworten nur dem obersten. */
    private String describeDevice() {
        if (equalizer != null) {
            return levels(equalizer);
        }
        Equalizer probe;
        try {
            probe = new Equalizer(0, ALL);
        } catch (RuntimeException e) {
            return "not offered by the device";
        }
        try {
            return levels(probe);
        } finally {
            probe.release();
        }
    }

    private static String levels(Equalizer equalizer) {
        try {
            short[] range = equalizer.getBandLevelRange();
            StringBuilder levels = new StringBuilder();
            for (short band = 0; band < equalizer.getNumberOfBands(); band++) {
                levels.append(band == 0 ? "" : "/").append(Math.round(equalizer.getBandLevel(band) / 100f));
            }
            return "device: " + equalizer.getNumberOfBands() + " bands, " + range[0] / 100 + " to " + range[1] / 100
                    + " dB, " + (equalizer.getEnabled() ? "active" : "inactive") + " at " + levels;
        } catch (RuntimeException e) {
            return "offered by the device, currently used by another app";
        }
    }
}
