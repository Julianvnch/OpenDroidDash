package app.opendroiddash.radio;

import android.view.View;
import android.widget.ImageButton;
import android.widget.TextView;

import app.opendroiddash.R;

/** Feld der Startseite, solange das Radio spielt: Logo, Frequenz, Ausschalter und nächster Sender. */
public final class RadioField {
    public static final long POLL_MS = 1500;

    private RadioField() {
    }

    public static boolean isPlaying(FmRadio radio) {
        return radio.state() == FmRadio.State.ON && Frequency.isFm(radio.frequency());
    }

    /** Räumt auf, bevor das Feld wieder etwas anderes zeigt. */
    public static void clear(View field) {
        field.findViewById(R.id.field_station).setVisibility(View.GONE);
        field.findViewById(R.id.field_icon).setVisibility(View.VISIBLE);
        ImageButton next = field.findViewById(R.id.field_next);
        next.setContentDescription(field.getResources().getString(R.string.next_track));
    }

    public static void show(View field, FmRadio radio, int accent) {
        int khz = radio.frequency();
        Station saved = Stations.at(Stations.load(field.getContext()), khz);
        Station station = saved == null ? Station.suggested(khz) : saved;
        boolean hasLogo = !station.name().isEmpty() || LogoImages.get(field.getContext(), station) != null;
        LogoView logo = field.findViewById(R.id.field_station);
        logo.setVisibility(hasLogo ? View.VISIBLE : View.GONE);
        logo.show(station, accent);
        field.findViewById(R.id.field_icon).setVisibility(hasLogo ? View.GONE : View.VISIBLE);
        TextView title = field.findViewById(R.id.field_title);
        title.setText(hasLogo ? Frequency.text(khz)
                : field.getResources().getString(R.string.mhz_value, Frequency.text(khz)));
        title.setMaxLines(1);
        title.setTextSize(28);
        field.findViewById(R.id.field_missing).setVisibility(View.GONE);
        ImageButton power = field.findViewById(R.id.field_play);
        power.setVisibility(View.VISIBLE);
        power.setImageResource(R.drawable.ic_power);
        power.setContentDescription(field.getResources().getString(R.string.radio_turn_off));
        power.setOnClickListener(v -> radio.turnOff());
        View next = field.findViewById(R.id.field_next);
        next.setVisibility(View.VISIBLE);
        next.setContentDescription(field.getResources().getString(R.string.radio_seek_up));
        next.setOnClickListener(v -> radio.skip(true));
    }
}
