package app.opendroiddash.fields;

import java.util.Locale;

/** Erkennt ZLINK5. */
final class ZlinkMatcher implements AppMatcher {
    /** Von mehreren Quellen genannter Paketname. */
    static final String KNOWN_PACKAGE = "com.zjinnova.zlink";

    @Override
    public int score(String packageName, String label, boolean systemApp) {
        String name = packageName.toLowerCase(Locale.ROOT);
        if (name.equals(KNOWN_PACKAGE)) {
            return 4;
        }
        if (name.startsWith("com.zjinnova.")) {
            return 3;
        }
        if (name.contains("zlink")) {
            return 2;
        }
        return NameMatcher.normalize(label).startsWith("zlink") ? 1 : NONE;
    }
}
