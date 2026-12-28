package app.opendroiddash.sound;

import app.opendroiddash.R;

/** Fertige Klangbilder, Pegel in dB an den Reglern von {@link Curve}. */
enum Preset {
    NEUTRAL(R.string.sound_neutral, 0, 0, 0, 0, 0),
    BASS(R.string.sound_bass, 7, 4, 0, 0, 1),
    POP(R.string.sound_pop, 3, 1, -1, 2, 4),
    ROCK(R.string.sound_rock, 5, 2, -2, 3, 5),
    CLASSIC(R.string.sound_classic, 3, 1, 0, 2, 3),
    SPEECH(R.string.sound_speech, -5, -1, 3, 4, 0),
    /** Selbst eingestellt, die Pegel stehen in {@link Sound}. */
    OWN(R.string.sound_own, 0, 0, 0, 0, 0);

    final int title;
    private final float[] gains;

    Preset(int title, float... gains) {
        this.title = title;
        this.gains = gains;
    }

    float[] gains() {
        return gains.clone();
    }

    static Preset of(String name) {
        for (Preset preset : values()) {
            if (preset.name().equals(name)) {
                return preset;
            }
        }
        return NEUTRAL;
    }
}
