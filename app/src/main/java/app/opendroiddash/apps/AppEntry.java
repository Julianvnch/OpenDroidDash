package app.opendroiddash.apps;

import android.content.ComponentName;
import android.graphics.Bitmap;

/** Eine startbare Anwendung. */
public final class AppEntry {
    public final String label;
    public final ComponentName component;
    public final Bitmap icon;

    AppEntry(String label, ComponentName component, Bitmap icon) {
        this.label = label;
        this.component = component;
        this.icon = icon;
    }
}
