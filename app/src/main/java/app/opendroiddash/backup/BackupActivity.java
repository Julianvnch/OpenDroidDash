package app.opendroiddash.backup;

import android.annotation.SuppressLint;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import java.util.Collections;
import java.util.List;

import app.opendroiddash.R;
import app.opendroiddash.ui.BaseActivity;
import app.opendroiddash.ui.TileDrawable;
import app.opendroiddash.util.Background;
import app.opendroiddash.util.Words;

/** Fahrten, Tankbuch und Einstellungen auf den USB-Stick sichern und von dort zurückholen. */
public final class BackupActivity extends BaseActivity {
    private static final int SHOWN = 3;

    /** Was die Seite zeigt, im Hintergrund zusammengestellt. */
    private static final class State {
        boolean stick;
        Archive.Info now;
        List<Backups.Found> found = Collections.emptyList();
    }

    private final BroadcastReceiver storage = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            load();
        }
    };
    private Backups.Found chosen;
    private boolean working;
    /** Meldung über das letzte Sichern oder 0. */
    private int result;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_backup);
        findViewById(R.id.backup_save).setOnClickListener(v -> save());
        findViewById(R.id.confirm).setOnClickListener(v -> ask(null));
        findViewById(R.id.confirm_no).setOnClickListener(v -> ask(null));
        findViewById(R.id.confirm_yes).setOnClickListener(v -> restore());
        TileDrawable.setActive(findViewById(R.id.confirm_yes), true);
    }

    @Override
    @SuppressLint("UnspecifiedRegisterReceiverFlag") // Von fremden Apps käme höchstens ein unnötiges Neuladen.
    protected void onStart() {
        super.onStart();
        IntentFilter filter = new IntentFilter(Intent.ACTION_MEDIA_MOUNTED);
        filter.addAction(Intent.ACTION_MEDIA_UNMOUNTED);
        filter.addAction(Intent.ACTION_MEDIA_BAD_REMOVAL);
        filter.addAction(Intent.ACTION_MEDIA_REMOVED);
        filter.addDataScheme("file");
        registerReceiver(storage, filter);
        load();
    }

    @Override
    protected void onStop() {
        super.onStop();
        unregisterReceiver(storage);
    }

    private void load() {
        Context app = getApplicationContext();
        Background.run(() -> {
            State state = new State();
            state.stick = !Backups.sticks(app).isEmpty();
            state.now = Backups.now(app);
            state.found = Backups.find(app);
            return state;
        }, state -> {
            if (!isDestroyed()) {
                show(state);
            }
        });
    }

    private void show(State state) {
        ((TextView) findViewById(R.id.backup_now)).setText(contents(state.now));
        TextView message = findViewById(R.id.backup_state);
        message.setText(working ? R.string.backup_running : !state.stick ? R.string.backup_no_stick
                : result != 0 ? result : R.string.backup_ready);
        message.setTextColor(color(!working && state.stick && result == R.string.backup_saved ? R.color.connected
                : !working && (!state.stick || result == R.string.backup_failed || result == R.string.backup_broken)
                        ? R.color.missed : R.color.text_secondary));
        View save = findViewById(R.id.backup_save);
        boolean ready = state.stick && !working;
        save.setEnabled(ready);
        save.setAlpha(ready ? 1 : 0.4f);
        TileDrawable.setActive(save, ready);

        ViewGroup list = findViewById(R.id.backup_list);
        list.removeAllViews();
        for (int i = 0; i < Math.min(SHOWN, state.found.size()); i++) {
            Backups.Found found = state.found.get(i);
            View row = getLayoutInflater().inflate(R.layout.item_backup, list, false);
            applyLook(row);
            ((TextView) row.findViewById(R.id.backup_date)).setText(date(found.info.time));
            ((TextView) row.findViewById(R.id.backup_contents)).setText(contents(found.info));
            row.setEnabled(!working);
            row.setOnClickListener(v -> ask(found));
            list.addView(row);
        }
        findViewById(R.id.backup_none).setVisibility(state.found.isEmpty() ? View.VISIBLE : View.GONE);
    }

    @SuppressWarnings("deprecation") // Die neue Fassung gibt es erst ab Android 6.
    private int color(int id) {
        return getResources().getColor(id);
    }

    private String contents(Archive.Info info) {
        return getResources().getQuantityString(R.plurals.backup_trips, info.trips, info.trips) + " · "
                + getResources().getQuantityString(R.plurals.backup_refuels, info.refuels, info.refuels);
    }

    private static String date(long time) {
        return Words.day(Words.pattern("yMMMMd"), time) + ", " + Words.date("HH:mm", time);
    }

    private void save() {
        begin();
        Context app = getApplicationContext();
        Background.run(() -> Backups.save(app), saved -> finished(saved ? R.string.backup_saved : R.string.backup_failed));
    }

    private void begin() {
        working = true;
        load();
    }

    private void finished(int message) {
        working = false;
        result = message;
        if (!isDestroyed()) {
            load();
        }
    }

    private void ask(Backups.Found found) {
        chosen = found;
        findViewById(R.id.confirm).setVisibility(found == null ? View.GONE : View.VISIBLE);
        if (found != null) {
            ((TextView) findViewById(R.id.confirm_text))
                    .setText(getString(R.string.backup_question, date(found.info.time)));
        }
    }

    private void restore() {
        Backups.Found found = chosen;
        ask(null);
        if (found == null || working) {
            return;
        }
        begin();
        Context app = getApplicationContext();
        Background.run(() -> Backups.prepare(app, found.file), ready -> {
            if (ready) {
                RestartActivity.restart(this);
            } else {
                finished(R.string.backup_broken);
            }
        });
    }

    @Override
    public void onBackPressed() {
        if (chosen != null) {
            ask(null);
        } else if (!working) {
            super.onBackPressed();
        }
    }
}
