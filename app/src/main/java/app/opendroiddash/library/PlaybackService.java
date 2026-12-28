package app.opendroiddash.library;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.media.AudioAttributes;
import android.media.AudioFocusRequest;
import android.media.AudioManager;
import android.media.MediaMetadata;
import android.media.MediaPlayer;
import android.media.session.MediaSession;
import android.media.session.PlaybackState;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.IBinder;
import android.os.PowerManager;
import android.util.Log;

import java.io.File;
import java.io.IOException;
import java.util.List;
import java.util.Random;

import app.opendroiddash.R;
import app.opendroiddash.media.OwnMusic;
import app.opendroiddash.media.PlayerActivity;
import app.opendroiddash.sound.Sound;

/**
 * Spielt die eigene Musik, auch während CarPlay oder die Navigation vorn ist. Gesteuert wird sie wie
 * jede Musik-App über ihre MediaSession, darüber kommen auch die Tasten am Lenkrad.
 * Alles läuft in einem eigenen Thread, damit ein langsamer Stick die Oberfläche nicht aufhält.
 */
public final class PlaybackService extends Service {
    private static final String CHANNEL = "music";
    private static final int NOTIFICATION = 2;
    private static final String SHUFFLE = "shuffle";
    private static final String REPEAT = "repeat";
    /** Danach springt "zurück" an den Anfang des Titels statt zum vorigen. */
    private static final int RESTART_MS = 5000;
    /** Beim Abstellen des Wagens ist der Strom sofort weg, deshalb wird die Stelle laufend gemerkt. */
    private static final int SAVE_MS = 15_000;
    /** So viele unlesbare Dateien nacheinander werden übersprungen. */
    private static final int MAX_FAILURES = 5;
    private static final int COVER_SIZE = 480;
    private static final float DUCKED = 0.3f;

    private static final class Request {
        final List<Song> songs;
        final int start;
        final boolean shuffle;

        Request(List<Song> songs, int start, boolean shuffle) {
            this.songs = songs;
            this.start = start;
            this.shuffle = shuffle;
        }
    }

    /** Übergabe von der Seite, eine lange Liste passt in keinen Intent. */
    private static volatile Request request;
    private static volatile boolean running;

    private final AudioManager.OnAudioFocusChangeListener focus = this::onFocus;
    private final Runnable save = this::saveRepeatedly;
    private final BroadcastReceiver ejected = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            String storage = intent.getData() == null ? null : intent.getData().getPath();
            if (song != null && storage != null && song.path.startsWith(storage + "/")) {
                pause();
                release();
            }
        }
    };
    private HandlerThread thread;
    private Handler handler;
    private AudioManager audio;
    private AudioFocusRequest focusRequest;
    /** Für alle Titel dieselbe, so bleibt der Equalizer beim Titelwechsel bestehen. */
    private int audioSession;
    private MediaSession session;
    private SavedQueue saved;
    private List<Song> songs;
    private Queue queue;
    private Song song;
    /** null, solange keine Datei offen ist. */
    private MediaPlayer player;
    private boolean prepared;
    private boolean playing;
    /** Kurze Unterbrechung, etwa eine Ansage: danach geht es weiter. */
    private boolean interrupted;
    private int startAt;
    private int failures;
    /** Zuletzt wurde zurück gesprungen, dann geht es auch über kaputte Dateien hinweg zurück. */
    private boolean backwards;

    /** Nur aus einer sichtbaren Seite aufrufen. */
    static void play(Context context, List<Song> songs, int start, boolean shuffle) {
        request = new Request(songs, start, shuffle);
        start(context);
    }

    /** Stellt die zuletzt gehörte Musik angehalten wieder bereit. Nur aus einer sichtbaren Seite aufrufen. */
    static void restore(Context context) {
        if (!running && new SavedQueue(context).exists()) {
            start(context);
        }
    }

    private static void start(Context context) {
        Intent intent = new Intent(context, PlaybackService.class);
        try {
            if (Build.VERSION.SDK_INT >= 26) {
                context.startForegroundService(intent);
            } else {
                context.startService(intent);
            }
        } catch (RuntimeException e) { // Android oder die Firmware erlaubt gerade keinen Dienst.
            Log.w("OpenDroidDash", "Musik startet nicht", e);
        }
    }

    @Override
    public void onCreate() {
        super.onCreate();
        running = true;
        try {
            startForeground(NOTIFICATION, notification());
        } catch (RuntimeException e) {
            Log.w("OpenDroidDash", "Musik läuft nur im Vordergrund", e);
        }
        thread = new HandlerThread("musik", android.os.Process.THREAD_PRIORITY_AUDIO);
        thread.start();
        handler = new Handler(thread.getLooper());
        audio = (AudioManager) getSystemService(AUDIO_SERVICE);
        saved = new SavedQueue(this);
        audioSession = audio.generateAudioSessionId();
        Sound.get(this).setMusicSession(audioSession);
        IntentFilter filter = new IntentFilter(Intent.ACTION_MEDIA_EJECT);
        filter.addAction(Intent.ACTION_MEDIA_UNMOUNTED);
        filter.addAction(Intent.ACTION_MEDIA_BAD_REMOVAL);
        filter.addDataScheme("file");
        registerReceiver(ejected, filter, null, handler);
        session = new MediaSession(this, "OpenDroidDash");
        session.setFlags(MediaSession.FLAG_HANDLES_MEDIA_BUTTONS | MediaSession.FLAG_HANDLES_TRANSPORT_CONTROLS);
        session.setSessionActivity(playerPage());
        session.setCallback(new Commands(), handler);
        handler.post(this::restoreSaved);
    }

    private Notification notification() {
        Notification.Builder builder;
        if (Build.VERSION.SDK_INT >= 26) {
            getSystemService(NotificationManager.class).createNotificationChannel(new NotificationChannel(
                    CHANNEL, getString(R.string.music), NotificationManager.IMPORTANCE_LOW));
            builder = new Notification.Builder(this, CHANNEL);
        } else {
            builder = new Notification.Builder(this).setPriority(Notification.PRIORITY_MIN);
        }
        return builder.setSmallIcon(R.drawable.ic_note)
                .setContentTitle(getString(R.string.music))
                .setContentIntent(playerPage())
                .setShowWhen(false)
                .setOngoing(true)
                .build();
    }

    private PendingIntent playerPage() {
        return PendingIntent.getActivity(this, 0, new Intent(this, PlayerActivity.class),
                Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_IMMUTABLE : 0);
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        handler.post(this::startRequested);
        return START_NOT_STICKY;
    }

    @Override
    public void onDestroy() {
        running = false;
        OwnMusic.setSession(null);
        Sound.get(this).clearMusicSession();
        unregisterReceiver(ejected);
        handler.removeCallbacksAndMessages(null);
        handler.post(() -> {
            savePosition();
            release();
            abandonFocus();
            session.release();
        });
        thread.quitSafely();
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    private final class Commands extends MediaSession.Callback {
        @Override
        public void onPlay() {
            play();
        }

        @Override
        public void onPause() {
            pause();
        }

        @Override
        public void onStop() {
            pause();
        }

        @Override
        public void onSkipToNext() {
            if (queue != null && queue.hasNext()) {
                backwards = false;
                goTo(queue.next(true), playing);
            }
        }

        @Override
        public void onSkipToPrevious() {
            if (queue == null) {
                return;
            }
            if (position() > RESTART_MS) {
                onSeekTo(0);
            } else {
                backwards = true;
                goTo(queue.previous(), playing);
            }
        }

        @Override
        public void onSeekTo(long position) {
            if (queue == null) {
                return;
            }
            startAt = (int) position;
            if (prepared) {
                player.seekTo(startAt);
            }
            savePosition();
            publish(startAt);
        }

        @Override
        public void onCustomAction(String action, Bundle extras) {
            if (queue == null) {
                return;
            }
            if (SHUFFLE.equals(action)) {
                queue.setShuffle(!queue.isShuffled());
            } else if (REPEAT.equals(action)) {
                queue.repeat = queue.repeat.following();
            }
            saved.saveModes(queue);
            publish(position());
        }
    }

    private void startRequested() {
        Request now = request;
        request = null;
        if (now == null) {
            return;
        }
        songs = now.songs;
        Queue.Repeat repeat = saved.repeat();
        queue = new Queue(songs.size(), now.start, now.shuffle, new Random());
        queue.repeat = repeat;
        failures = 0;
        backwards = false;
        goTo(queue.current(), true);
        saved.save(songs);
        saved.saveModes(queue);
    }

    private void restoreSaved() {
        songs = request == null ? saved.load() : null;
        if (songs == null || songs.isEmpty()) {
            if (request == null) {
                stopSelf();
            }
            return;
        }
        queue = new Queue(songs.size(), saved.current(songs.size()), saved.shuffle(), new Random());
        queue.repeat = saved.repeat();
        show(songs.get(queue.current()));
        startAt = saved.position();
        publish(startAt);
    }

    /** @param number Titel der Liste oder {@link Queue#END}, dann hält die Musik wieder am Anfang */
    private void goTo(int number, boolean play) {
        if (number == Queue.END) {
            queue.rewind();
            play = false;
        }
        show(songs.get(queue.current()));
        startAt = 0;
        release();
        if (play) {
            play();
        } else {
            pause();
        }
        savePosition();
    }

    /** Meldet den Titel sofort, Angaben und Cover aus der Datei folgen. */
    private void show(Song now) {
        song = now;
        publishSong(now, now.duration);
        Covers.load(now.path, COVER_SIZE, cover -> handler.post(() -> {
            if (song == now && cover != null) {
                OwnMusic.setCover(now.path, cover);
                publishSong(now, duration());
            }
        }));
    }

    private void publishSong(Song now, long duration) {
        session.setMetadata(new MediaMetadata.Builder()
                .putString(MediaMetadata.METADATA_KEY_MEDIA_ID, now.path)
                .putString(MediaMetadata.METADATA_KEY_TITLE, now.title)
                .putString(MediaMetadata.METADATA_KEY_ARTIST, now.artist)
                .putString(MediaMetadata.METADATA_KEY_ALBUM, now.album)
                .putLong(MediaMetadata.METADATA_KEY_DURATION, duration)
                .build());
    }

    private void play() {
        if (song == null) {
            return;
        }
        if (!requestFocus()) { // Etwa während eines Telefonats.
            pause();
            return;
        }
        playing = true;
        interrupted = false;
        if (player == null) {
            open();
        } else if (prepared) {
            player.start();
        }
        publish(position());
        handler.removeCallbacks(save);
        handler.postDelayed(save, SAVE_MS);
    }

    private void pause() {
        if (queue == null) {
            return;
        }
        startAt = position();
        playing = false;
        interrupted = false;
        if (prepared && player.isPlaying()) {
            player.pause();
        }
        handler.removeCallbacks(save);
        savePosition();
        publish(startAt);
    }

    private void open() {
        MediaPlayer opened = new MediaPlayer();
        player = opened;
        prepared = false;
        opened.setAudioAttributes(attributes());
        opened.setAudioSessionId(audioSession);
        opened.setWakeMode(this, PowerManager.PARTIAL_WAKE_LOCK);
        opened.setOnPreparedListener(ready -> {
            if (player == ready) {
                onPrepared();
            }
        });
        opened.setOnCompletionListener(ended -> {
            backwards = false;
            goTo(queue.next(false), true);
        });
        opened.setOnErrorListener((failed, what, extra) -> {
            Log.w("OpenDroidDash", "Titel nicht abspielbar: " + what + "/" + extra);
            if (player == failed) {
                onFailed();
            }
            return true;
        });
        try {
            opened.setDataSource(song.path);
            opened.prepareAsync();
        } catch (IOException | RuntimeException e) {
            Log.w("OpenDroidDash", "Titel nicht lesbar", e);
            onFailed();
        }
    }

    private void onPrepared() {
        prepared = true;
        failures = 0;
        if (startAt > 0) {
            player.seekTo(startAt);
        }
        if (playing) {
            player.start();
        }
        if (song.duration != player.getDuration()) { // Die Medienliste kennt die Länge nicht immer.
            publishSong(song, duration());
        }
        publish(startAt);
    }

    /** Überspringt kaputte Dateien. Fehlt der ganze Stick, wartet die Musik an derselben Stelle. */
    private void onFailed() {
        if (prepared) { // Mitten im Titel; der kaputte Player nennt seine Stelle nicht mehr.
            startAt = saved.position();
        }
        release();
        failures++;
        boolean gone = !new File(song.path).canRead();
        int next = gone || failures > MAX_FAILURES ? Queue.END
                : backwards ? queue.previous() : queue.next(true);
        if (next == Queue.END || songs.size() == 1) {
            pause();
        } else {
            goTo(next, playing);
        }
    }

    private void release() {
        if (player != null) {
            player.release();
            player = null;
        }
        prepared = false;
    }

    private int position() {
        return prepared ? player.getCurrentPosition() : startAt;
    }

    private long duration() {
        return prepared ? Math.max(0, player.getDuration()) : song.duration;
    }

    private void publish(int position) {
        int state = !playing ? PlaybackState.STATE_PAUSED
                : prepared ? PlaybackState.STATE_PLAYING : PlaybackState.STATE_BUFFERING;
        long actions = PlaybackState.ACTION_PLAY | PlaybackState.ACTION_PAUSE | PlaybackState.ACTION_PLAY_PAUSE
                | PlaybackState.ACTION_STOP | PlaybackState.ACTION_SEEK_TO | PlaybackState.ACTION_SKIP_TO_PREVIOUS;
        if (queue.hasNext()) {
            actions |= PlaybackState.ACTION_SKIP_TO_NEXT;
        }
        boolean shuffle = queue.isShuffled();
        int repeat = queue.repeat == Queue.Repeat.OFF ? R.drawable.ic_repeat_off
                : queue.repeat == Queue.Repeat.ALL ? R.drawable.ic_repeat : R.drawable.ic_repeat_one;
        int repeatName = queue.repeat == Queue.Repeat.OFF ? R.string.repeat_off
                : queue.repeat == Queue.Repeat.ALL ? R.string.repeat_all : R.string.repeat_one;
        session.setPlaybackState(new PlaybackState.Builder()
                .setState(state, position, state == PlaybackState.STATE_PLAYING ? 1 : 0)
                .setActions(actions)
                .addCustomAction(SHUFFLE, getString(shuffle ? R.string.shuffle_on : R.string.shuffle_off),
                        shuffle ? R.drawable.ic_shuffle : R.drawable.ic_shuffle_off)
                .addCustomAction(REPEAT, getString(repeatName), repeat)
                .build());
        if (!session.isActive()) {
            session.setActive(true);
            OwnMusic.setSession(session.getSessionToken());
        }
    }

    private void saveRepeatedly() {
        savePosition();
        handler.postDelayed(save, SAVE_MS);
    }

    private void savePosition() {
        if (queue != null) {
            saved.savePlace(queue.current(), position());
        }
    }

    private static AudioAttributes attributes() {
        return new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build();
    }

    @SuppressWarnings("deprecation") // Vor Android 8 gibt es nur diesen Weg.
    private boolean requestFocus() {
        int result;
        if (Build.VERSION.SDK_INT >= 26) {
            if (focusRequest == null) {
                focusRequest = new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                        .setAudioAttributes(attributes())
                        .setOnAudioFocusChangeListener(focus, handler)
                        .build();
            }
            result = audio.requestAudioFocus(focusRequest);
        } else {
            result = audio.requestAudioFocus(focus, AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN);
        }
        return result == AudioManager.AUDIOFOCUS_REQUEST_GRANTED;
    }

    @SuppressWarnings("deprecation")
    private void abandonFocus() {
        if (Build.VERSION.SDK_INT >= 26) {
            if (focusRequest != null) {
                audio.abandonAudioFocusRequest(focusRequest);
            }
        } else {
            audio.abandonAudioFocus(focus);
        }
    }

    private void onFocus(int change) {
        if (Build.VERSION.SDK_INT < 26) {
            // Vor Android 8 kommt die Meldung im UI-Thread, ab Android 8 im eigenen.
            handler.post(() -> applyFocus(change));
        } else {
            applyFocus(change);
        }
    }

    private void applyFocus(int change) {
        switch (change) {
            case AudioManager.AUDIOFOCUS_GAIN:
                setVolume(1);
                if (interrupted) {
                    play();
                }
                break;
            case AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK:
                setVolume(DUCKED);
                break;
            case AudioManager.AUDIOFOCUS_LOSS_TRANSIENT:
                boolean resume = playing || interrupted;
                pause();
                interrupted = resume;
                break;
            default: // CarPlay, Radio oder eine andere App spielt jetzt.
                pause();
        }
    }

    private void setVolume(float volume) {
        if (player != null) {
            player.setVolume(volume, volume);
        }
    }
}
