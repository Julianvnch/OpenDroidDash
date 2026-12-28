package app.opendroiddash.home;

import android.content.pm.ResolveInfo;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.TextView;

import java.util.List;

import app.opendroiddash.R;
import app.opendroiddash.ui.BaseActivity;

/** Wechsel zwischen OpenDroidDash und dem ursprünglichen Launcher. */
public final class HomeActivity extends BaseActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_home);
    }

    @Override
    protected void onResume() {
        super.onResume();
        render();
    }

    private void render() {
        boolean offered = HomeController.isOffered(this);
        boolean isDefault = HomeController.isDefault(this);
        List<ResolveInfo> others = HomeController.otherLaunchers(this);

        ((TextView) findViewById(R.id.status)).setText(isDefault ? R.string.home_status_default
                : offered ? R.string.home_status_offered : R.string.home_status_off);

        ViewGroup actions = findViewById(R.id.actions);
        actions.removeAllViews();
        for (ResolveInfo launcher : others) {
            CharSequence label = launcher.loadLabel(getPackageManager());
            addButton(actions, getString(R.string.open_original, label),
                    v -> HomeController.open(this, launcher));
        }
        // Ohne anderen Launcher bliebe der Bildschirm nach dem Abschalten leer.
        if (offered && !others.isEmpty()) {
            addButton(actions, getString(R.string.restore_original), v -> {
                HomeController.setOffered(this, false);
                HomeController.goHome(this);
            });
        }
        if (!isDefault) {
            addButton(actions, getString(R.string.make_default), v -> {
                HomeController.setOffered(this, true);
                HomeController.openChooser(this);
            });
        }
    }

    private void addButton(ViewGroup parent, String text, View.OnClickListener listener) {
        Button button = (Button) LayoutInflater.from(this)
                .inflate(R.layout.item_action, parent, false);
        applyLook(button);
        button.setText(text);
        button.setOnClickListener(listener);
        parent.addView(button);
    }
}
