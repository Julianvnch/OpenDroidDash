package app.opendroiddash.diagnostics;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class RadioAppsTest {
    @Test
    public void nurHerstellerAppsZaehlen() {
        for (String name : new String[]{"com.hcn.autoradio", "com.hcn.mediaservice",
                "com.auto.hcamera", "com.autochips.bluetooth", "com.zjinnova.zlink"}) {
            assertTrue(name, RadioApps.isFromVendor(name));
        }
        for (String name : new String[]{"com.spotify.music", "com.android.launcher3",
                "com.automattic.android", "app.opendroiddash"}) {
            assertFalse(name, RadioApps.isFromVendor(name));
        }
    }
}
