package ai.jabrig.android;

import android.app.Notification;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;

public final class JabrigNotificationListener extends NotificationListenerService {

    public static volatile String lastNotification = "";

    @Override
    public void onNotificationPosted(StatusBarNotification sbn) {
        if (sbn == null || sbn.getNotification() == null || sbn.getNotification().extras == null) {
            return;
        }
        String text = sbn.getNotification().extras.getString(Notification.EXTRA_TEXT, "");
        if (text != null && !text.isBlank()) {
            lastNotification = text;
        }
    }

    @Override
    public void onNotificationRemoved(StatusBarNotification sbn) {
        if (sbn != null && sbn.getNotification() != null && sbn.getNotification().extras != null) {
            String text = sbn.getNotification().extras.getString(Notification.EXTRA_TEXT, "");
            if (text != null && text.equals(lastNotification)) {
                lastNotification = "";
            }
        }
    }
}
