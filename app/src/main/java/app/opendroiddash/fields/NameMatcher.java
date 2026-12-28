package app.opendroiddash.fields;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/**
 * Erkennt Apps an ihrem genauen Namen oder Paket. Die Namen des Radioherstellers gehen vor, weil
 * dessen Apps mit der Hardware verbunden sind.
 */
final class NameMatcher implements AppMatcher {
    static final AppMatcher NAVIGATION = new NameMatcher(
            Arrays.asList("navigation", "navi", "gps", "karten", "maps"),
            Arrays.asList("com.google.android.apps.maps", "com.waze", "com.sygic.aura",
                    "com.here.app.maps", "net.osmand.plus", "net.osmand"));
    /** Das Telefon läuft am Radio über Bluetooth, daher steht dessen App vor der Telefon-App. */
    static final AppMatcher PHONE = new NameMatcher(
            Arrays.asList("bluetooth", "btphone", "bttelefon", "bt", "bluetoothphone",
                    "bluetoothtelefon", "telefon", "phone"),
            Arrays.asList("com.android.dialer", "com.google.android.dialer"));

    private final List<String> labels;
    private final List<String> packages;

    private NameMatcher(List<String> labels, List<String> packages) {
        this.labels = labels;
        this.packages = packages;
    }

    /** Weiter vorn in der Liste bedeutet eine höhere Bewertung. */
    @Override
    public int score(String packageName, String label, boolean systemApp) {
        int index = labels.indexOf(normalize(label));
        if (index >= 0) {
            return 1 + packages.size() + labels.size() - index;
        }
        index = packages.indexOf(packageName.toLowerCase(Locale.ROOT));
        return index >= 0 ? packages.size() - index : NONE;
    }

    static String normalize(String label) {
        return label.toLowerCase(Locale.ROOT).replaceAll("[\\s_/-]", "");
    }
}
