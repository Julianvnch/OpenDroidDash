package app.opendroiddash.radio;

import android.content.Context;
import android.content.res.Resources;
import android.util.Log;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import app.opendroiddash.R;

/**
 * Sender aus {@code personal_stations} in personal.xml, eine Zeile je Sender: MHz | Name | Farbe | Bild. Ohne Bild setzt
 * {@link LogoImages} den Namen als Schriftzug.
 */
public final class Logo {
    private static List<Logo> all = Collections.emptyList();

    final String title;
    /** Bild als Ressource oder 0. */
    final int image;
    /** Farbe des Lichts auf Karte und Hintergrund. */
    final int color;
    final int[] frequencies;

    private Logo(String title, int image, int color, int[] frequencies) {
        this.title = title;
        this.image = image;
        this.color = color;
        this.frequencies = frequencies;
    }

    /** Einmal beim Start der App. */
    public static void load(Context context) {
        Resources resources = context.getResources();
        List<Logo> logos = new ArrayList<>();
        for (String line : resources.getStringArray(R.array.personal_stations)) {
            String[] parts = line.split("\\|", -1);
            String picture = parts.length > 3 ? parts[3].trim() : "";
            int image = picture.isEmpty() ? 0
                    : resources.getIdentifier(picture, "drawable", context.getPackageName());
            if (image == 0 && !picture.isEmpty()) {
                Log.w("OpenDroidDash", "Senderlogo fehlt, der Name muss mit logo_ beginnen: " + picture);
            }
            Logo logo = parse(line, image);
            if (logo == null) {
                Log.w("OpenDroidDash", "Sender nicht lesbar: " + line);
            } else {
                logos.add(logo);
            }
        }
        set(logos);
    }

    static void set(List<Logo> logos) {
        all = Collections.unmodifiableList(new ArrayList<>(logos));
    }

    /** @return null, wenn Frequenz oder Name fehlen */
    static Logo parse(String line, int image) {
        String[] parts = line.split("\\|", -1);
        if (parts.length < 2 || parts[1].trim().isEmpty()) {
            return null;
        }
        String[] texts = parts[0].trim().split("[,;\\s]+");
        int[] frequencies = new int[texts.length];
        try {
            for (int i = 0; i < texts.length; i++) {
                frequencies[i] = (int) Math.round(Double.parseDouble(texts[i]) * 1000);
                if (!Frequency.isFm(frequencies[i])) {
                    return null;
                }
            }
            String color = parts.length > 2 ? parts[2].trim().replace("#", "") : "";
            return new Logo(parts[1].trim(), image,
                    color.isEmpty() ? 0 : 0xFF000000 | Integer.parseInt(color, 16), frequencies);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    static List<Logo> all() {
        return all;
    }

    /** @return null, wenn auf der Frequenz kein bekannter Sender liegt */
    static Logo at(int khz) {
        for (Logo logo : all) {
            for (int frequency : logo.frequencies) {
                if (frequency == khz) {
                    return logo;
                }
            }
        }
        return null;
    }

    static Logo named(String name) {
        for (Logo logo : all) {
            if (logo.title.equals(name)) {
                return logo;
            }
        }
        return null;
    }
}
