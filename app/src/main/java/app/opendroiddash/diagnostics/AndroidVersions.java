package app.opendroiddash.diagnostics;

/**
 * Prüft, ob die angezeigte Android-Version glaubwürdig ist. Verkäufer ändern gern den sichtbaren
 * Versionstext; API-Level und vorhandene Systemklassen verraten die echte Version.
 */
final class AndroidVersions {
    /** Index 0 entspricht API 21. */
    private static final String[] RELEASES = {
            "5.0", "5.1", "6.0", "7.0", "7.1", "8.0", "8.1", "9", "10", "11", "12", "12", "13",
            "14", "15", "16"};
    private static final int FIRST_API = 21;

    /** Je eine Systemklasse, die mit dem genannten API-Level eingeführt wurde. */
    private static final Object[][] MARKERS = {
            {33, "android.window.OnBackInvokedDispatcher"},
            {31, "android.window.SplashScreen"},
            {30, "android.view.WindowMetrics"},
            {29, "android.app.role.RoleManager"},
            {28, "android.graphics.ImageDecoder"},
            {26, "android.app.NotificationChannel"},
            {24, "android.icu.text.DateFormat"},
            {23, "android.app.VoiceInteractor$PickOptionRequest"},
    };

    private AndroidVersions() {
    }

    /** Offizielle Versionsnummer zum API-Level oder null, wenn unbekannt. */
    static String releaseFor(int api) {
        int index = api - FIRST_API;
        return index >= 0 && index < RELEASES.length ? RELEASES[index] : null;
    }

    /** false nur, wenn Versionstext und API-Level sich eindeutig widersprechen. */
    static boolean isPlausible(String release, int api) {
        String expected = releaseFor(api);
        return expected == null || release.equals(expected) || release.startsWith(expected + ".");
    }

    /** Höchstes API-Level, dessen Systemklasse wirklich vorhanden ist; 0, wenn keine passt. */
    static int provenApi() {
        for (Object[] marker : MARKERS) {
            try {
                Class.forName((String) marker[1]);
                return (Integer) marker[0];
            } catch (ClassNotFoundException e) {
                // Nächstältere Version prüfen.
            }
        }
        return 0;
    }
}
