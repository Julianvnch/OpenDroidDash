package app.opendroiddash.phone;

import android.content.Context;
import android.view.View;
import android.widget.ImageButton;
import android.widget.TextView;

import app.opendroiddash.R;

/**
 * Musik des Handys im Musikfeld der Startseite: Titel, Pause und Weiter. Fragt den Bluetooth-Dienst des Radios nur,
 * solange die Startseite offen ist, und holt den Ton erst, wenn jemand auf Wiedergabe tippt.
 */
public final class PhoneMusic {
    private final Context context;
    private final CarBluetooth.Listener listener;
    private final CarBluetooth bluetooth;
    private boolean started;
    /** Zuletzt lief die Musik des Handys, nicht die einer App oder das Radio. */
    private boolean last;

    /** @param listener Titel oder Wiedergabe haben sich geändert */
    public PhoneMusic(Context context, Runnable listener) {
        this.context = context;
        this.listener = listener::run;
        bluetooth = CarBluetooth.get(context);
    }

    /** Ohne den Dienst des Radios passiert nichts. */
    public void start() {
        if (!started && CarBluetooth.isAvailable(context)) {
            started = true;
            bluetooth.open(listener, CarBluetooth.SLOW_POLL_MS);
        }
    }

    public void stop() {
        if (started) {
            started = false;
            bluetooth.close(listener);
        }
    }

    /**
     * @param otherPlays gerade spielt eine App oder das Radio
     * @param otherKnown es gibt den Titel einer App, wenn auch angehalten
     */
    public boolean isShown(boolean otherPlays, boolean otherKnown) {
        if (otherPlays) {
            last = false;
            return false;
        }
        CarBluetooth.Status status = bluetooth.status();
        if (!started || bluetooth.state() == CarBluetooth.State.FAILED || !status.enabled || status.phone == null) {
            return false;
        }
        CarBluetooth.Music music = bluetooth.music();
        last |= music.playing;
        return music.playing || !music.title.isEmpty() && (last || !otherKnown);
    }

    /** Füllt ein Feld der Startseite, dessen Symbol bleibt. */
    public void show(View field) {
        CarBluetooth.Music music = bluetooth.music();
        boolean titled = !music.title.isEmpty();
        TextView title = field.findViewById(R.id.field_title);
        title.setText(titled ? music.title : context.getString(R.string.phone_no_title));
        title.setMaxLines(2);
        title.setTextSize(24);
        String artist = music.artist.isEmpty() ? bluetooth.status().phone.name : music.artist;
        TextView line = field.findViewById(R.id.field_missing);
        line.setText(artist);
        line.setVisibility(artist.isEmpty() ? View.GONE : View.VISIBLE);
        ImageButton play = field.findViewById(R.id.field_play);
        play.setVisibility(View.VISIBLE);
        play.setImageResource(music.playing ? R.drawable.ic_pause : R.drawable.ic_play);
        play.setContentDescription(context.getString(music.playing ? R.string.pause : R.string.play));
        play.setOnClickListener(v -> {
            if (bluetooth.music().playing) {
                bluetooth.control(CarBluetooth.MUSIC_PAUSE);
            } else {
                bluetooth.takeSound();
                bluetooth.control(CarBluetooth.MUSIC_PLAY);
            }
        });
        View next = field.findViewById(R.id.field_next);
        next.setVisibility(View.VISIBLE);
        next.setOnClickListener(v -> bluetooth.control(CarBluetooth.MUSIC_NEXT));
    }

    /** Die Telefonseite soll gleich die Musik zeigen. */
    public void openNext() {
        PhoneActivity.showMusicNext(context);
    }
}
