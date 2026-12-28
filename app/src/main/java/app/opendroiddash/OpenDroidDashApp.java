package app.opendroiddash;

import android.app.Application;
import android.content.res.Configuration;

import java.io.BufferedReader;
import java.io.FileReader;
import java.io.IOException;

import app.opendroiddash.backup.Backups;
import app.opendroiddash.radio.Logo;
import app.opendroiddash.safety.CrashGuard;
import app.opendroiddash.sound.Sound;
import app.opendroiddash.street.MapImport;
import app.opendroiddash.ui.Palette;
import app.opendroiddash.util.Words;

public final class OpenDroidDashApp extends Application {
    @Override
    public void onCreate() {
        super.onCreate();
        if (isRestarting()) {
            return; // Der Nebenprozess beendet nur den alten und startet neu.
        }
        Backups.applyPrepared(this);
        MapImport.applyPrepared(this);
        CrashGuard.install(this);
        readPersonal();
        Sound.get(this).refresh();
    }

    private void readPersonal() {
        Palette.load(this);
        Words.load(this);
        Logo.load(this);
    }

    /** Neue Sprache in den Android-Einstellungen. */
    @Override
    public void onConfigurationChanged(Configuration configuration) {
        super.onConfigurationChanged(configuration);
        readPersonal();
    }

    private static boolean isRestarting() {
        try (BufferedReader in = new BufferedReader(new FileReader("/proc/self/cmdline"))) {
            String name = in.readLine();
            return name != null && name.trim().endsWith(":neustart");
        } catch (IOException e) {
            return false;
        }
    }
}
