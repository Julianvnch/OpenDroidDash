package app.opendroiddash.fields;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class MatcherTest {
    private final AppMatcher zlink = new ZlinkMatcher();
    private final AppMatcher radio = new RadioMatcher();

    @Test
    public void zlinkExactPackageBeatsLookalikes() {
        int exact = zlink.score("com.zjinnova.zlink", "", false);
        int vendor = zlink.score("com.zjinnova.zlink5", "", false);
        int lookalike = zlink.score("com.example.zlink.guide", "", false);
        assertTrue(exact > vendor);
        assertTrue(vendor > lookalike);
        assertTrue(lookalike > AppMatcher.NONE);
        assertEquals(AppMatcher.NONE, zlink.score("com.android.settings", "", true));
    }

    @Test
    public void zlinkMatchesLabelVariants() {
        assertTrue(zlink.score("com.example", "ZLINK5", false) > 0);
        assertTrue(zlink.score("com.example", "Z-Link", false) > 0);
        assertTrue(zlink.score("com.example", "z link 5", false) > 0);
        assertEquals(AppMatcher.NONE, zlink.score("com.example", "Blitzlink", false));
    }

    @Test
    public void radioFindsVendorApp() {
        assertTrue(radio.score("com.android.fmradio", "", true) > 0);
        assertTrue(radio.score("com.hcn.autoradio", "Funk", false) > radio.score("com.android.fmradio", "", true));
        assertTrue(radio.score("com.vendor.car.radio", "", true) > 0);
        assertTrue(radio.score("com.example", "FM Radio", true) > 0);
        assertTrue(radio.score("com.example", "Radio", true) > radio.score("com.example", "Radio", false));
    }

    @Test
    public void radioIgnoresInternetRadio() {
        assertEquals(AppMatcher.NONE, radio.score("de.radio.android", "", false));
        assertEquals(AppMatcher.NONE, radio.score("com.example", "TuneIn Radio", false));
        assertEquals(AppMatcher.NONE, radio.score("com.example", "radio.de", false));
    }

    @Test
    public void vendorNamesBeatKnownPackages() {
        AppMatcher navigation = NameMatcher.NAVIGATION;
        assertTrue(navigation.score("com.vendor.navi", "Navigation", true)
                > navigation.score("com.google.android.apps.maps", "Google Maps", false));
        assertTrue(navigation.score("com.google.android.apps.maps", "Google Maps", false) > 0);
        assertEquals(AppMatcher.NONE, navigation.score("com.example", "Navigator Games", false));
    }

    @Test
    public void bluetoothBeatsDialer() {
        AppMatcher phone = NameMatcher.PHONE;
        assertTrue(phone.score("com.vendor.bt", "BT Phone", true)
                > phone.score("com.android.dialer", "Phone", true));
        assertTrue(phone.score("com.vendor.bt", "Bluetooth", true)
                > phone.score("com.android.dialer", "Telefon", true));
    }
}
