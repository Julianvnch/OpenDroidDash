package app.opendroiddash.backup;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.os.Process;

import app.opendroiddash.MainActivity;

/**
 * Startet OpenDroidDash neu, damit zurückgeholte Daten oder eine neue Karte überall gelten. Läuft in einem eigenen Prozess, der den alten
 * beendet und danach selbst verschwindet.
 */
public final class RestartActivity extends Activity {
    private static final String EXTRA_PROCESS = "process";

    public static void restart(Activity from) {
        from.startActivity(new Intent(from, RestartActivity.class).putExtra(EXTRA_PROCESS, Process.myPid())
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        int old = getIntent().getIntExtra(EXTRA_PROCESS, 0);
        if (old > 0) {
            Process.killProcess(old);
        }
        startActivity(new Intent(this, MainActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
        overridePendingTransition(0, 0);
        finish();
        Runtime.getRuntime().exit(0);
    }
}
