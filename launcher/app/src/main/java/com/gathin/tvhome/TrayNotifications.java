package com.gathin.tvhome;

import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;

/**
 * Lets the quick settings tray list the TV's notifications and clear them. Needs the user to allow it:
 * cmd notification allow_listener com.gathin.tvhome/.TrayNotifications (or Settings, Notification access).
 * Nothing is stored or sent anywhere; the tray reads the list while it is on screen.
 */
public final class TrayNotifications extends NotificationListenerService {
    private static volatile TrayNotifications instance;

    @Override
    public void onListenerConnected() {
        instance = this;
    }

    @Override
    public void onListenerDisconnected() {
        instance = null;
    }

    /** The notifications worth showing: not ongoing (media, downloads) and not a group's summary line. */
    static java.util.List<StatusBarNotification> active() {
        java.util.List<StatusBarNotification> out = new java.util.ArrayList<>();
        TrayNotifications s = instance;
        if (s == null) return out;
        try {
            for (StatusBarNotification n : s.getActiveNotifications()) {
                if (!n.isOngoing() && (n.getNotification().flags & android.app.Notification.FLAG_GROUP_SUMMARY) == 0) out.add(n);
            }
        } catch (RuntimeException e) {
            // the system dropped the binding: show none
        }
        return out;
    }

    static void clearAll() {
        TrayNotifications s = instance;
        if (s == null) return;
        try {
            s.cancelAllNotifications();
        } catch (RuntimeException e) {
            // nothing to clear
        }
    }
}
