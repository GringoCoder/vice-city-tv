package com.gringocoder.vicecity;

import android.app.Notification;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;

import java.util.ArrayList;
import java.util.List;

/**
 * Lets the quick tray list the TV's notifications and clear them. It needs the user's permission once:
 * {@code cmd notification allow_listener com.gringocoder.vicecity/.TrayNotifications}. Nothing is stored
 * or sent anywhere; the tray reads the list while it is on screen.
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

    /** What is worth showing: not ongoing (media, downloads) and not a group's summary line. */
    static List<StatusBarNotification> current() {
        List<StatusBarNotification> out = new ArrayList<>();
        TrayNotifications service = instance;
        if (service == null) return out;
        try {
            for (StatusBarNotification n : service.getActiveNotifications()) {
                boolean summary = (n.getNotification().flags & Notification.FLAG_GROUP_SUMMARY) != 0;
                if (!n.isOngoing() && !summary) out.add(n);
            }
        } catch (RuntimeException e) {
            // the system dropped the binding: show none
        }
        return out;
    }

    static void clearAll() {
        TrayNotifications service = instance;
        if (service == null) return;
        try {
            service.cancelAllNotifications();
        } catch (RuntimeException e) {
            // nothing to clear
        }
    }
}
