package app.opendroiddash.diagnostics;

import android.app.AlertDialog;
import android.content.Context;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;

import app.opendroiddash.R;
import app.opendroiddash.ui.BaseActivity;
import app.opendroiddash.util.Background;

/** Zeigt die Gerätedaten an, speichert sie als Textdatei und exportiert Apps des Radios. */
public final class DiagnosticsActivity extends BaseActivity {
    private static final String FILE_NAME = "opendroiddash-report.txt";

    private Report report;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_diagnostics);
        View save = findViewById(R.id.save);
        save.setEnabled(false);
        save.setOnClickListener(v -> save());
        View export = findViewById(R.id.export);
        export.setEnabled(false);
        export.setOnClickListener(v ->
                new ExportFlow(this, (TextView) v, report.toText()).start());
        Context app = getApplicationContext();
        Background.run(() -> new DeviceInspector(app).inspect(), this::show);
    }

    private void show(Report result) {
        if (isDestroyed()) {
            return;
        }
        report = result;
        findViewById(R.id.save).setEnabled(true);
        findViewById(R.id.export).setEnabled(true);
        findViewById(R.id.loading).setVisibility(View.GONE);
        ViewGroup list = findViewById(R.id.list);
        LayoutInflater inflater = LayoutInflater.from(this);
        for (Report.Section section : result.sections) {
            TextView header = (TextView) inflater.inflate(R.layout.item_section, list, false);
            header.setText(section.title);
            applyLook(header);
            list.addView(header);
            for (String[] row : section.rows) {
                View view = inflater.inflate(R.layout.item_row, list, false);
                applyLook(view);
                ((TextView) view.findViewById(R.id.name)).setText(row[0]);
                ((TextView) view.findViewById(R.id.value)).setText(row[1]);
                list.addView(view);
            }
        }
    }

    private void save() {
        Context app = getApplicationContext();
        String text = report.toText();
        Background.run(() -> writeToAllStorages(app, text), paths -> {
            if (isDestroyed()) {
                return;
            }
            new AlertDialog.Builder(this)
                    .setTitle(paths.isEmpty() ? R.string.save_failed : R.string.saved)
                    .setMessage(paths)
                    .setPositiveButton(android.R.string.ok, null)
                    .show();
        });
    }

    /** Schreibt in die App-Ordner aller Speicher, also auch auf einen erkannten USB-Stick. */
    private static String writeToAllStorages(Context context, String text) {
        StringBuilder paths = new StringBuilder();
        for (File dir : context.getExternalFilesDirs(null)) {
            if (dir == null) {
                continue; // Speicher derzeit nicht verfügbar.
            }
            File file = new File(dir, FILE_NAME);
            try (FileOutputStream out = new FileOutputStream(file)) {
                out.write(text.getBytes(StandardCharsets.UTF_8));
                AppExport.writeThrough(out);
                paths.append(file.getPath()).append('\n');
            } catch (IOException e) {
                // Schreibgeschützter Speicher: Die übrigen werden trotzdem versucht.
            }
        }
        return paths.toString().trim();
    }
}
