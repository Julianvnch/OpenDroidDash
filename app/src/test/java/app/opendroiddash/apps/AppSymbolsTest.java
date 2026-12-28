package app.opendroiddash.apps;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;

import org.junit.Test;

import app.opendroiddash.R;

public class AppSymbolsTest {
    @Test
    public void findsCommonAppsByLabel() {
        assertEquals(R.drawable.app_calendar, AppSymbols.find("com.example", "Kalender", false));
        assertEquals(R.drawable.app_files, AppSymbols.find("com.example", "File Manager", false));
        assertEquals(R.drawable.app_carplay, AppSymbols.find("com.zjinnova.zlink", "ZLINK5", false));
        assertEquals(R.drawable.app_mail, AppSymbols.find("com.example", "E-Mail", false));
    }

    /** Übliche Hersteller-Apps eines Autoradios mit MediaTek-Plattform. */
    @Test
    public void knowsTheAppsOfTheRadio() {
        String[][] apps = {{"com.hcn.autouserguide", "Anweisungen"}, {"com.hcn.autoeq", "Ausgleich"},
                {"com.hcn.autosetting", "Auto Einstellungen"}, {"com.auto.hcamera", "Av In"},
                {"com.hcn.canupgrade", "Canbus-Upgrade"}, {"com.hcn.autocan", "CarInfo"},
                {"com.hcn.autoradio", "Funk"}, {"com.hcn.autoupdate", "Lokales Upgrade"},
                {"com.hcn.mcuupgrade", "MCU-Upgrade"}, {"com.hcn.screensaver", "ScreenSaver"},
                {"com.hcn.swc", "SWC"}, {"com.hcn.themepicker", "Theme"}, {"com.syt.tmps", "TPMS"},
                {"com.hcn.gallery", "ImageScan"}, {"com.autochips.bluetooth", "BT Musik"},
                {"com.mediatek.filemanager", "Dateimanager"}};
        for (String[] app : apps) {
            assertNotEquals(app[1], 0, AppSymbols.find(app[0], app[1], true));
        }
        assertEquals(R.drawable.app_radio, AppSymbols.find("com.hcn.autoradio", "Funk", true));
    }

    @Test
    public void labelBeatsPackage() {
        assertEquals(R.drawable.app_radio, AppSymbols.find("com.vendor.music", "Radio", true));
    }

    @Test
    public void packageCountsOnlyForSystemApps() {
        assertEquals(R.drawable.app_clock, AppSymbols.find("com.android.deskclock", "Horloge", true));
        assertEquals(0, AppSymbols.find("com.example.video", "Netzkino", false));
    }

    @Test
    public void brandsKeepTheirLogo() {
        assertEquals(0, AppSymbols.find("com.spotify.music", "Spotify", true));
        assertEquals(0, AppSymbols.find("com.google.android.apps.photos", "Fotos", true));
        assertEquals(0, AppSymbols.find("com.google.android.apps.maps", "Maps", true));
        assertEquals(0, AppSymbols.find("de.radio.android", "radio.de", false));
    }
}
