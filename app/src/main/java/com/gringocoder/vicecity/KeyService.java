package com.gringocoder.vicecity;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.AccessibilityServiceInfo;
import android.content.Context;
import android.content.Intent;
import android.media.AudioManager;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.KeyEvent;
import android.view.accessibility.AccessibilityEvent;

import java.util.Map;

/**
 * The remote's keys, seen before any app: Settings opens the quick tray, an app button (Netflix, Prime,
 * YouTube...) launches its app, and a held Volume button repeats quickly and then faster still.
 */
public final class KeyService extends AccessibilityService {
    private static final long VOLUME_DELAY_MS = 400;
    private static final long VOLUME_TICK_MS = 40;
    private static final long FASTER_AFTER_MS = 1000;
    private static final long FASTEST_AFTER_MS = 2500;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private Runnable volumeRepeat;

    @Override
    protected void onServiceConnected() {
        super.onServiceConnected();
        // Ask for the key stream in code as well as in the XML: some firmware only honours it from here.
        AccessibilityServiceInfo info = getServiceInfo();
        if (info != null) {
            info.flags |= AccessibilityServiceInfo.FLAG_REQUEST_FILTER_KEY_EVENTS;
            setServiceInfo(info);
        }
    }

    @Override
    protected boolean onKeyEvent(KeyEvent event) {
        Config config = Config.load(this);
        int key = event.getKeyCode();

        if (key == KeyEvent.KEYCODE_SETTINGS || key == config.number("settings_keycode", 83)) {
            if (event.getAction() == KeyEvent.ACTION_UP) {
                startActivity(new Intent(this, TrayActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            }
            return true;
        }

        Map<Integer, String> appKeys = config.appKeys();
        String pkg = appKeys.get(key);
        if (pkg != null) {
            if (event.getAction() == KeyEvent.ACTION_DOWN && event.getRepeatCount() == 0) {
                Intent launch = Logos.launchIntent(getPackageManager(), pkg);
                if (launch != null) startActivity(launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            }
            return true;
        }

        if ((key == KeyEvent.KEYCODE_VOLUME_UP || key == KeyEvent.KEYCODE_VOLUME_DOWN) && config.flag("faster_volume", true)) {
            handleVolume(event);
            return true;
        }
        return false;
    }

    private void handleVolume(KeyEvent event) {
        int direction = event.getKeyCode() == KeyEvent.KEYCODE_VOLUME_UP ? AudioManager.ADJUST_RAISE : AudioManager.ADJUST_LOWER;
        if (event.getAction() == KeyEvent.ACTION_UP) {
            stopVolumeRepeat();
            return;
        }
        if (event.getRepeatCount() != 0) return;   // the repeat below does the work for a held key
        stopVolumeRepeat();
        AudioManager audio = getSystemService(AudioManager.class);
        if (audio == null) return;
        audio.adjustVolume(direction, AudioManager.FLAG_SHOW_UI);
        final long start = SystemClock.uptimeMillis();
        volumeRepeat = new Runnable() {
            @Override
            public void run() {
                long held = SystemClock.uptimeMillis() - start;
                int steps = held >= FASTEST_AFTER_MS ? 3 : held >= FASTER_AFTER_MS ? 2 : 1;
                for (int i = 1; i < steps; i++) audio.adjustVolume(direction, 0);
                audio.adjustVolume(direction, AudioManager.FLAG_SHOW_UI);
                handler.postDelayed(this, VOLUME_TICK_MS);
            }
        };
        handler.postDelayed(volumeRepeat, VOLUME_DELAY_MS);
    }

    private void stopVolumeRepeat() {
        if (volumeRepeat != null) handler.removeCallbacks(volumeRepeat);
        volumeRepeat = null;
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) {
        // keys only
    }

    @Override
    public void onInterrupt() {
        stopVolumeRepeat();
    }

    @Override
    public boolean onUnbind(Intent intent) {
        stopVolumeRepeat();
        return super.onUnbind(intent);
    }
}
