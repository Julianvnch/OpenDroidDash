package app.opendroiddash.radio;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Erkennt an der Version, ob die Radio-App des Herstellers die Befehle versteht, die {@link FmRadio}
 * kennt. Neuere Fassungen haben dieselben Nummern anders vergeben.
 */
final class RadioVersion {
    /** Hinter "V.1.0." steht das Baudatum als JJMMTTSSMM. Fassungen ab 2026 schreiben das Jahr vierstellig. */
    private static final Pattern NAME = Pattern.compile("V\\.1\\.0\\.(\\d{10})");
    /** Neueste Fassung mit den bekannten Nummern. Schon V.1.0.2512171412 benutzt andere. */
    private static final long NEWEST = 2511061418L;

    private RadioVersion() {
    }

    /** @param name Versionsname der Radio-App oder null */
    static boolean isKnown(String name) {
        Matcher matcher = NAME.matcher(name == null ? "" : name);
        return matcher.matches() && Long.parseLong(matcher.group(1)) <= NEWEST;
    }
}
