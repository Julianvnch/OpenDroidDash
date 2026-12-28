package app.opendroiddash.diagnostics;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.pm.PackageManager;
import android.text.TextUtils;
import android.widget.TextView;

import java.io.File;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import app.opendroiddash.R;
import app.opendroiddash.apps.AppEntry;
import app.opendroiddash.apps.AppRepository;
import app.opendroiddash.util.Background;

/** Fragt, welche Apps kopiert werden, und exportiert sie nacheinander. Startet keine davon. */
final class ExportFlow {
    private final Activity activity;
    private final Context app;
    private final TextView button;
    private final String report;

    private final List<String> packages = new ArrayList<>();
    private final List<String> skipped = new ArrayList<>();
    private final Set<String> places = new LinkedHashSet<>();

    /** @param button zeigt während des Exports den Fortschritt */
    ExportFlow(Activity activity, TextView button, String report) {
        this.activity = activity;
        this.app = activity.getApplicationContext();
        this.button = button;
        this.report = report;
    }

    void start() {
        Background.run(() -> new RadioApps(app), found -> {
            if (isGone()) {
                return;
            }
            List<String> labels = new ArrayList<>();
            List<Runnable> actions = new ArrayList<>();
            if (found.radio != null) {
                labels.add(activity.getString(R.string.export_radio, found.radioLabel));
                actions.add(() -> export(Collections.singleton(found.radio)));
            }
            if (!found.packages.isEmpty()) {
                labels.add(activity.getString(R.string.export_all, found.packages.size()));
                actions.add(() -> export(found.packages));
            }
            labels.add(activity.getString(R.string.export_other));
            actions.add(this::chooseApp);
            choose(R.string.export_what, labels, actions);
        });
    }

    private void chooseApp() {
        Background.run(() -> AppRepository.load(app, 1), apps -> {
            if (isGone()) {
                return;
            }
            List<String> labels = new ArrayList<>();
            List<Runnable> actions = new ArrayList<>();
            for (AppEntry entry : apps) {
                String packageName = entry.component.getPackageName();
                labels.add(entry.label + " (" + packageName + ")");
                actions.add(() -> export(Collections.singleton(packageName)));
            }
            choose(R.string.export_choose, labels, actions);
        });
    }

    private void choose(int title, List<String> labels, List<Runnable> actions) {
        new AlertDialog.Builder(activity)
                .setTitle(title)
                .setItems(labels.toArray(new String[0]), (dialog, which) -> actions.get(which).run())
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    private void export(Collection<String> selection) {
        packages.addAll(selection);
        button.setEnabled(false);
        exportNext(0);
    }

    /** Eine App je Durchgang, damit der Fortschritt sichtbar ist. Endet, wenn die Seite geschlossen wird. */
    private void exportNext(int index) {
        if (index == packages.size()) {
            showResult();
            return;
        }
        String packageName = packages.get(index);
        button.setText(activity.getString(R.string.export_running, index + 1, packages.size()));
        Background.run(() -> {
            try {
                return new AppExport(app, packageName, report).save();
            } catch (PackageManager.NameNotFoundException e) {
                return Collections.<String>emptyList(); // Inzwischen deinstalliert.
            }
        }, paths -> {
            if (isGone()) {
                return;
            }
            if (paths.isEmpty()) {
                skipped.add(packageName);
            }
            for (String path : paths) {
                places.add(packages.size() == 1 ? path : new File(path).getParent());
            }
            exportNext(index + 1);
        });
    }

    private void showResult() {
        button.setEnabled(true);
        button.setText(R.string.export_apps);
        List<String> message = new ArrayList<>();
        if (!places.isEmpty()) {
            message.add(activity.getString(R.string.exported_hint, TextUtils.join("\n", places)));
        }
        if (!skipped.isEmpty()) {
            message.add(activity.getString(R.string.export_skipped, TextUtils.join("\n", skipped)));
        }
        new AlertDialog.Builder(activity)
                .setTitle(activity.getString(R.string.exported,
                        packages.size() - skipped.size(), packages.size()))
                .setMessage(TextUtils.join("\n\n", message))
                .setPositiveButton(android.R.string.ok, null)
                .show();
    }

    private boolean isGone() {
        return activity.isFinishing() || activity.isDestroyed();
    }
}
