package app.opendroiddash.media;

import android.graphics.Bitmap;
import android.media.session.MediaController;
import android.media.session.PlaybackState;
import android.os.SystemClock;

import java.util.Collections;
import java.util.List;

/** Aktueller Titel einer App samt Steuerung. */
public final class Track {
    public final String title;
    public final String artist;
    public final String album;
    /** Quadratisch und abgerundet, oder null. */
    public final Bitmap cover;
    public final boolean playing;
    public final String app;
    /** Kennung, die die App dem Titel gibt, oder null. */
    public final String id;
    /** Millisekunden, 0 wenn unbekannt, etwa bei Radiosendern. */
    public final long duration;
    /** Zusätzliche Tasten der App, zum Beispiel Zufallswiedergabe. */
    final List<PlaybackState.CustomAction> extras;
    final Bitmap source;
    private final MediaController controller;
    private final PlaybackState state;

    Track(MediaController controller, PlaybackState state, String title, String artist, String album,
            long duration, String id, Bitmap source, Bitmap cover) {
        this.controller = controller;
        this.state = state;
        this.title = title;
        this.artist = artist;
        this.album = album;
        this.duration = Math.max(0, duration);
        this.id = id;
        this.source = source;
        this.cover = cover;
        app = controller.getPackageName();
        int now = state == null ? PlaybackState.STATE_NONE : state.getState();
        playing = now == PlaybackState.STATE_PLAYING || now == PlaybackState.STATE_BUFFERING;
        extras = state == null ? Collections.<PlaybackState.CustomAction>emptyList() : state.getCustomActions();
    }

    public void togglePlay() {
        if (playing) {
            controller.getTransportControls().pause();
        } else {
            controller.getTransportControls().play();
        }
    }

    public void next() {
        controller.getTransportControls().skipToNext();
    }

    public void previous() {
        controller.getTransportControls().skipToPrevious();
    }

    void seekTo(long position) {
        controller.getTransportControls().seekTo(position);
    }

    void run(PlaybackState.CustomAction extra) {
        controller.getTransportControls().sendCustomAction(extra, extra.getExtras());
    }

    public boolean hasNext() {
        return allows(PlaybackState.ACTION_SKIP_TO_NEXT);
    }

    boolean hasPrevious() {
        return allows(PlaybackState.ACTION_SKIP_TO_PREVIOUS);
    }

    boolean canSeek() {
        return duration > 0 && state != null && (state.getActions() & PlaybackState.ACTION_SEEK_TO) != 0;
    }

    /** Apps, die gar nichts melden, bekommen alle Tasten. */
    private boolean allows(long action) {
        return state == null || state.getActions() == 0 || (state.getActions() & action) != 0;
    }

    /** Jetzige Stelle in Millisekunden. Apps melden sie nur bei Änderungen, dazwischen wird gerechnet. */
    long position() {
        if (state == null) {
            return 0;
        }
        long position = state.getPosition();
        if (state.getState() == PlaybackState.STATE_PLAYING && state.getLastPositionUpdateTime() > 0) {
            position += (long) ((SystemClock.elapsedRealtime() - state.getLastPositionUpdateTime())
                    * state.getPlaybackSpeed());
        }
        return Math.max(0, duration > 0 ? Math.min(position, duration) : position);
    }

    boolean sameTitle(Track other) {
        return other != null && title.equals(other.title) && artist.equals(other.artist) && app.equals(other.app);
    }

    /** true, wenn es nichts neu zu zeichnen gibt. Eine reine Zeitmeldung im erwarteten Takt zählt nicht. */
    boolean sameAs(Track other) {
        return sameTitle(other) && album.equals(other.album) && duration == other.duration
                && playing == other.playing && source == other.source
                && controller.getSessionToken().equals(other.controller.getSessionToken())
                && canSeek() == other.canSeek() && hasNext() == other.hasNext()
                && hasPrevious() == other.hasPrevious() && sameExtras(other.extras)
                && Math.abs(position() - other.position()) < 700;
    }

    private boolean sameExtras(List<PlaybackState.CustomAction> others) {
        if (extras.size() != others.size()) {
            return false;
        }
        for (int i = 0; i < extras.size(); i++) {
            if (!extras.get(i).getAction().equals(others.get(i).getAction())
                    || extras.get(i).getIcon() != others.get(i).getIcon()) {
                return false;
            }
        }
        return true;
    }
}
