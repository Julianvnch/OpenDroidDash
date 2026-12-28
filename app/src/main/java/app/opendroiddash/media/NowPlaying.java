package app.opendroiddash.media;

import android.content.Context;
import android.graphics.Bitmap;
import android.media.MediaMetadata;
import android.media.session.MediaController;
import android.media.session.MediaSession;
import android.media.session.MediaSessionManager;
import android.media.session.PlaybackState;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Titel und Steuerung der laufenden Musik, nur zwischen {@link #start()} und {@link #stop()}. */
public final class NowPlaying {
    public interface Listener {
        /** @param track null, wenn keine App einen Titel meldet oder die Freigabe fehlt */
        void onTrack(Track track);
    }

    private final Context context;
    private final Listener listener;
    private final MediaSessionManager manager;
    private final int coverSize;
    private final float coverRadius;
    private final List<Session> watched = new ArrayList<>();
    private final MediaSessionManager.OnActiveSessionsChangedListener sessions = this::watch;
    private final Runnable own = this::watchAll;
    /** true: nur was OpenDroidDash selbst spielt. */
    private boolean ownOnly;
    private Track track;

    /** Eine App mit Medien. Merkt sich die Daten, denn jede Abfrage überträgt das ganze Cover neu. */
    private final class Session extends MediaController.Callback {
        final MediaController controller;
        MediaMetadata data;
        PlaybackState state;

        Session(MediaController controller) {
            this.controller = controller;
            data = controller.getMetadata();
            state = controller.getPlaybackState();
            controller.registerCallback(this);
        }

        @Override
        public void onMetadataChanged(MediaMetadata metadata) {
            data = metadata;
            update();
        }

        @Override
        public void onPlaybackStateChanged(PlaybackState now) {
            state = now;
            update();
        }
    }

    /** @param coverSize Kantenlänge des Covers in Pixeln */
    public NowPlaying(Context context, int coverSize, float coverRadius, Listener listener) {
        this.context = context;
        this.listener = listener;
        manager = (MediaSessionManager) context.getSystemService(Context.MEDIA_SESSION_SERVICE);
        this.coverSize = coverSize;
        this.coverRadius = coverRadius;
    }

    /** Übergeht andere Apps. Vor {@link #start()} aufrufen. */
    public NowPlaying ownOnly() {
        ownOnly = true;
        return this;
    }

    public void start() {
        OwnMusic.listen(own);
        if (!ownOnly && active(context) != null) {
            manager.addOnActiveSessionsChangedListener(sessions, MediaAccess.component(context));
        }
        watchAll();
    }

    private void watchAll() {
        watch(ownOnly ? null : active(context));
    }

    public void stop() {
        if (manager != null) { // Manche Firmware lässt den Dienst ganz weg.
            manager.removeOnActiveSessionsChangedListener(sessions);
        }
        OwnMusic.unlisten(own);
        unwatch();
    }

    /** Alle Apps, die gerade Medien anmelden, oder null ohne Freigabe. */
    public static List<MediaController> active(Context context) {
        try {
            return ((MediaSessionManager) context.getSystemService(Context.MEDIA_SESSION_SERVICE))
                    .getActiveSessions(MediaAccess.component(context));
        } catch (RuntimeException e) { // Ohne Freigabe oder ohne den Dienst.
            return null;
        }
    }

    private void watch(List<MediaController> active) {
        unwatch();
        for (MediaController controller : active == null ? Collections.<MediaController>emptyList() : active) {
            watched.add(new Session(controller));
        }
        MediaSession.Token session = OwnMusic.session();
        if (session != null && !isWatched(session)) { // Ohne Freigabe nennt Android die eigene Musik nicht.
            watched.add(new Session(new MediaController(context, session)));
        }
        update();
    }

    private boolean isWatched(MediaSession.Token token) {
        for (Session session : watched) {
            if (session.controller.getSessionToken().equals(token)) {
                return true;
            }
        }
        return false;
    }

    private void unwatch() {
        for (Session session : watched) {
            session.controller.unregisterCallback(session);
        }
        watched.clear();
    }

    private void update() {
        Track best = null;
        for (Session session : watched) {
            Track candidate = read(session);
            // Android nennt die zuletzt benutzte App zuerst; spielt eine andere, geht sie vor.
            if (candidate != null && (best == null || candidate.playing && !best.playing)) {
                best = candidate;
            }
        }
        if (best == null ? track != null : !best.sameAs(track)) {
            track = best;
            listener.onTrack(best);
        }
    }

    private Track read(Session session) {
        MediaMetadata data = session.data;
        if (data == null) {
            return null;
        }
        String title = text(data, MediaMetadata.METADATA_KEY_TITLE, MediaMetadata.METADATA_KEY_DISPLAY_TITLE);
        if (title.isEmpty()) {
            return null;
        }
        Bitmap source = data.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART);
        source = source != null ? source : data.getBitmap(MediaMetadata.METADATA_KEY_ART);
        source = source != null ? source : data.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON);
        if (session.controller.getSessionToken().equals(OwnMusic.session())) {
            source = OwnMusic.cover(data.getString(MediaMetadata.METADATA_KEY_MEDIA_ID));
        }
        boolean known = track != null && track.source == source;
        return new Track(session.controller, session.state, title,
                text(data, MediaMetadata.METADATA_KEY_ARTIST, MediaMetadata.METADATA_KEY_ALBUM_ARTIST,
                        MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE),
                text(data, MediaMetadata.METADATA_KEY_ALBUM),
                data.getLong(MediaMetadata.METADATA_KEY_DURATION),
                data.getString(MediaMetadata.METADATA_KEY_MEDIA_ID), source, known ? track.cover : RoundCover.of(source, coverSize, coverRadius));
    }

    private static String text(MediaMetadata data, String... keys) {
        for (String key : keys) {
            CharSequence text = data.getText(key);
            if (text != null && !text.toString().trim().isEmpty()) {
                return text.toString().trim();
            }
        }
        return "";
    }
}
