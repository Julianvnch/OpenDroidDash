package app.opendroiddash.radio;

import android.graphics.Color;
import android.view.View;
import android.widget.TextView;

import app.opendroiddash.R;
import app.opendroiddash.speed.SpeedMonitor;
import app.opendroiddash.speed.SpeedView;
import app.opendroiddash.street.StreetInfo;
import app.opendroiddash.ui.BaseActivity;

/** Gemeinsames der Radio-Seiten: Kopf mit Tempo und Limit, dahinter das Licht des Senders. */
abstract class RadioPage extends BaseActivity {
    private SpeedMonitor speed;
    private SpeedView speedView;
    private StationLight light;

    final void setUp(int layout, int title) {
        setContentView(layout);
        light = new StationLight(this);
        addBackdrop(light);
        ((TextView) findViewById(R.id.radio_title)).setText(title);
        speedView = findViewById(R.id.speed);
        speedView.setCompact();
        speed = new SpeedMonitor(this, this::showSpeed);
    }

    /** @param color 0 für kein Licht, dann gilt das normale Umgebungslicht */
    final void showLight(RadioStyle style, int color) {
        boolean lit = color != 0 && !look().black;
        light.show(style, lit ? color | 0xFF000000 : Color.TRANSPARENT);
        showAmbient(!lit);
    }

    /** Kein Eintrag der Symbolleiste. */
    @Override
    protected int railItem() {
        return 0;
    }

    @Override
    protected void onStart() {
        super.onStart();
        speed.start();
    }

    @Override
    protected void onStop() {
        super.onStop();
        speed.stop();
    }

    private void showSpeed(SpeedMonitor.State state, int kmh, StreetInfo street) {
        if (state == SpeedMonitor.State.OK) {
            speedView.showSpeed(kmh, street.limit);
        } else {
            speedView.showMessage("");
        }
    }

    static void show(View view, boolean visible) {
        view.setVisibility(visible ? View.VISIBLE : View.GONE);
    }
}
