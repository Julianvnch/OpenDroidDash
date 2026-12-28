package app.opendroiddash.media;

import android.graphics.Bitmap;
import android.media.session.MediaSession;
import android.os.Handler;
import android.os.Looper;

/**
 * Musik, die OpenDroidDash selbst spielt. Sie erscheint wie jede andere App in {@link NowPlaying}, braucht
 * dafür aber keine Freigabe. Das Cover geht direkt hierüber, denn Android verkleinert es unterwegs.
 */
public final class OwnMusic {
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static volatile MediaSession.Token session;
    private static volatile Cover cover = new Cover(null, null);
    /** Nur im UI-Thread. */
    private static Runnable listener;

    private static final class Cover {
        final String song;
        final Bitmap image;

        Cover(String song, Bitmap image) {
            this.song = song;
            this.image = image;
        }
    }

    private OwnMusic() {
    }

    /** @param token null, wenn OpenDroidDash nichts mehr spielt */
    public static void setSession(MediaSession.Token token) {
        session = token;
        MAIN.post(() -> {
            if (listener != null) {
                listener.run();
            }
        });
    }

    /** @param song Kennung des Titels, wie sie auch die Session als Medien-ID nennt */
    public static void setCover(String song, Bitmap image) {
        cover = new Cover(song, image);
    }

    static MediaSession.Token session() {
        return session;
    }

    static Bitmap cover(String song) {
        Cover now = cover;
        return now.song != null && now.song.equals(song) ? now.image : null;
    }

    /** @param changed läuft im UI-Thread, sobald OpenDroidDash anfängt oder aufhört zu spielen */
    static void listen(Runnable changed) {
        listener = changed;
    }

    static void unlisten(Runnable changed) {
        if (listener == changed) {
            listener = null;
        }
    }
}
