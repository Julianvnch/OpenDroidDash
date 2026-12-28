package app.opendroiddash.fields;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/**
 * Erkennt die FM-Radio-App des Herstellers. Internetradio-Apps heißen oft ähnlich, deshalb zählt
 * bei nachinstallierten Apps nur ein eindeutiger Name.
 */
final class RadioMatcher implements AppMatcher {
    /** Funk auf Geräten mit MediaTek-Plattform, dessen Dienst die eigene Radio-Seite steuert. */
    private static final String KNOWN_PACKAGE = "com.hcn.autoradio";
    private static final List<String> EXACT =
            Arrays.asList("radio", "fm", "fmradio", "radiofm", "ukw", "ukwradio");

    @Override
    public int score(String packageName, String label, boolean systemApp) {
        String name = packageName.toLowerCase(Locale.ROOT);
        if (name.equals(KNOWN_PACKAGE)) {
            return 5;
        }
        if (name.contains("fmradio")) {
            return 4;
        }
        if (systemApp && name.contains("radio")) {
            return 3;
        }
        if (EXACT.contains(NameMatcher.normalize(label))) {
            return systemApp ? 2 : 1;
        }
        return NONE;
    }
}
