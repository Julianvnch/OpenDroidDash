package com.zjinnova.zlink;

import android.app.Activity;
import android.os.Bundle;
import android.widget.TextView;

/** Attrappe für Emulator-Tests, enthält keinerlei CarPlay-Funktion. */
public final class FakeActivity extends Activity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        TextView text = new TextView(this);
        text.setText("ZLINK5-Attrappe");
        setContentView(text);
    }
}
