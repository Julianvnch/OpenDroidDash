package app.opendroiddash.media;

import android.content.ComponentName;
import android.content.Context;
import android.provider.Settings;
import android.service.notification.NotificationListenerService;

/**
 * Android gibt Musiktitel nur an Apps mit Benachrichtigungszugriff. Dieser Dienst ist dafür nötig und
 * tut sonst nichts, insbesondere liest er keine Benachrichtigungen.
 */
public final class MediaAccess extends NotificationListenerService {
    public static boolean isAllowed(Context context) {
        String allowed = Settings.Secure.getString(context.getContentResolver(), "enabled_notification_listeners");
        for (String name : (allowed == null ? "" : allowed).split(":")) {
            if (component(context).equals(ComponentName.unflattenFromString(name))) {
                return true;
            }
        }
        return false;
    }

    static ComponentName component(Context context) {
        return new ComponentName(context, MediaAccess.class);
    }
}
