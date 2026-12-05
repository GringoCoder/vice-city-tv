package com.gathin.tvhome;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.os.Bundle;
import android.provider.Settings;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.GridLayout;
import android.widget.ScrollView;
import android.widget.TextClock;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

/**
 * The panel the remote's Settings button opens when {@code settings_key_panel} is on (HomeKeyService):
 * a few glass rows under the Settings pill, over Home or whatever app is playing. Translucent and in a
 * task of its own, so the app behind keeps running and Back returns to it. Pressing Settings again
 * closes the panel.
 */
public final class QuickSettingsActivity extends Activity {
    @Override
    protected void attachBaseContext(android.content.Context base) {
        super.attachBaseContext(LauncherLocale.wrap(base));   // locale
    }


    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        float d = getResources().getDisplayMetrics().density;
        int screenW = getResources().getDisplayMetrics().widthPixels;
        FrameLayout scrim = new FrameLayout(this);
        scrim.setBackgroundColor(0x99000000);   // Home dims behind the tray, as on Google TV
        scrim.setOnClickListener(v -> finish());

        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        int pad = Math.round(22 * d);
        panel.setPadding(pad, pad, pad, pad);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xF21C222D);
        bg.setCornerRadius(28 * d);
        bg.setStroke(Math.round(d), 0x22FFFFFF);
        panel.setBackground(bg);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(Math.round(screenW * 0.32f),
                ViewGroup.LayoutParams.MATCH_PARENT, Gravity.END);
        lp.setMargins(0, Math.round(16 * d), Math.round(20 * d), Math.round(16 * d));
        scrim.addView(panel, lp);

        // Header: date and time on the left, the gear (TV settings) on the right.
        LinearLayout header = new LinearLayout(this);
        header.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout when = new LinearLayout(this);
        when.setOrientation(LinearLayout.VERTICAL);
        when.addView(clock("EEE, MMM d", "EEE, MMM d", 13, 0xB3FFFFFF, false));
        when.addView(clock("h:mm a", "HH:mm", 26, 0xFFFFFFFF, true));
        header.addView(when, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        ImageView gear = new ImageView(this);
        gear.setImageResource(R.drawable.ic_settings);
        int gp = Math.round(12 * d);
        gear.setPadding(gp, gp, gp, gp);
        gear.setBackground(tileBackground(d, 24));
        gear.setFocusable(true);
        gear.setClickable(true);
        gear.setContentDescription(getString(R.string.tv_settings));
        gear.setOnClickListener(v -> open(SystemSettings.intent(this, Settings.ACTION_SETTINGS)));
        header.addView(gear, new LinearLayout.LayoutParams(Math.round(48 * d), Math.round(48 * d)));
        panel.addView(header);

        GridLayout grid = new GridLayout(this);
        grid.setColumnCount(2);
        LinearLayout.LayoutParams gridLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        gridLp.topMargin = Math.round(18 * d);
        panel.addView(grid, gridLp);
        addTile(grid, R.drawable.ic_apps, R.string.quick_screensaver, new Intent().setClassName("com.android.systemui", "com.android.systemui.Somnambulator"));   // starts the screensaver now
        addTile(grid, R.drawable.ic_wifi, R.string.quick_network, SystemSettings.intent(this, Settings.ACTION_WIFI_SETTINGS));
        addTile(grid, R.drawable.ic_lock_open, R.string.quick_accounts,
                tv("com.google.android.tv.settings.AccountActivity"), new Intent(Settings.ACTION_SYNC_SETTINGS));
        addTile(grid, R.drawable.ic_bluetooth, R.string.quick_bluetooth,
                tv("com.tcl.settings.accessories.AccessoriesActivity"), SystemSettings.intent(this, Settings.ACTION_BLUETOOTH_SETTINGS));
        addTile(grid, R.drawable.ic_sound, R.string.quick_sound, tclPanel("sound"),
                tv("com.android.tv.settings.device.displaysound.DisplaySoundActivity"));
        addTile(grid, R.drawable.ic_picture, R.string.quick_picture, SystemSettings.displayIntent(this));
        addTile(grid, R.drawable.ic_widgets, R.string.quick_apps, SystemSettings.intent(this, Settings.ACTION_MANAGE_APPLICATIONS_SETTINGS));
        // Through Home, so it rebuilds with the new choices when Launcher settings closes.
        addTile(grid, R.drawable.ic_home_settings, R.string.quick_launcher,
                new Intent(this, MainActivity.class).setAction(MainActivity.ACTION_LAUNCHER_SETTINGS));
        // Notifications under the tiles, then Clear all, as on Google TV.
        ScrollView scroll = new ScrollView(this);
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(list);
        LinearLayout.LayoutParams scrollLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        scrollLp.topMargin = Math.round(14 * d);
        panel.addView(scroll, scrollLp);
        fillNotifications(list, d);
        setContentView(scrim);
        grid.getChildAt(1).requestFocus();   // Wi-Fi, the one most often wanted
    }

    private void fillNotifications(LinearLayout list, float d) {
        java.util.List<android.service.notification.StatusBarNotification> items = TrayNotifications.active();
        if (items.isEmpty()) {
            TextView none = new TextView(this);
            none.setText(R.string.quick_no_notifications);
            none.setTextColor(0x80FFFFFF);
            none.setTextSize(13);
            none.setPadding(Math.round(8 * d), Math.round(8 * d), 0, 0);
            list.addView(none);
            return;
        }
        for (android.service.notification.StatusBarNotification n : items) {
            android.os.Bundle extras = n.getNotification().extras;
            CharSequence title = extras.getCharSequence(android.app.Notification.EXTRA_TITLE);
            CharSequence text = extras.getCharSequence(android.app.Notification.EXTRA_TEXT);
            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.VERTICAL);
            int pad = Math.round(14 * d);
            card.setPadding(pad, Math.round(10 * d), pad, Math.round(10 * d));
            card.setBackground(tileBackground(d, 18));
            card.setFocusable(true);
            card.setClickable(true);
            TextView t = new TextView(this);
            t.setText(title);
            t.setTextColor(0xFFFFFFFF);
            t.setTextSize(14);
            t.setSingleLine(true);
            card.addView(t);
            TextView body = new TextView(this);
            body.setText(text);
            body.setTextColor(0xB3FFFFFF);
            body.setTextSize(12);
            body.setMaxLines(3);
            body.setEllipsize(android.text.TextUtils.TruncateAt.END);
            card.addView(body);
            card.setOnClickListener(v -> {
                try {
                    if (n.getNotification().contentIntent != null) n.getNotification().contentIntent.send();
                } catch (android.app.PendingIntent.CanceledException e) {
                    Toast.makeText(this, R.string.not_available, Toast.LENGTH_SHORT).show();
                }
                finish();
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.bottomMargin = Math.round(8 * d);
            list.addView(card, lp);
        }
        TextView clear = new TextView(this);
        clear.setText(R.string.quick_clear_all);
        clear.setTextColor(0xFFFFFFFF);
        clear.setTextSize(13);
        clear.setGravity(Gravity.CENTER);
        clear.setBackground(tileBackground(d, 18));
        clear.setFocusable(true);
        clear.setClickable(true);
        clear.setOnClickListener(v -> {
            TrayNotifications.clearAll();
            finish();
        });
        list.addView(clear, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Math.round(48 * d)));
    }

    private TextClock clock(String f12, String f24, int sp, int color, boolean bold) {
        TextClock c = new TextClock(this);
        c.setFormat12Hour(f12);
        c.setFormat24Hour(f24);
        c.setTextSize(sp);
        c.setTextColor(color);
        if (bold) c.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        return c;
    }

    /** A rounded tile that lights up white-edged under focus. */
    private static StateListDrawable tileBackground(float d, int radiusDp) {
        GradientDrawable focused = new GradientDrawable();
        focused.setColor(0x4DFFFFFF);
        focused.setCornerRadius(radiusDp * d);
        focused.setStroke(Math.round(2 * d), 0xFFFFFFFF);
        GradientDrawable rest = new GradientDrawable();
        rest.setColor(0x1FFFFFFF);
        rest.setCornerRadius(radiusDp * d);
        StateListDrawable list = new StateListDrawable();
        list.addState(new int[] {android.R.attr.state_focused}, focused);
        list.addState(new int[] {}, rest);
        return list;
    }

    private void addTile(GridLayout grid, int icon, int title, Intent target) {
        addTile(grid, icon, title, target, null);
    }

    private void addTile(GridLayout grid, int icon, int title, Intent target, Intent fallback) {
        float d = getResources().getDisplayMetrics().density;
        LinearLayout tile = new LinearLayout(this);
        tile.setGravity(Gravity.CENTER_VERTICAL);
        tile.setPadding(Math.round(12 * d), 0, Math.round(6 * d), 0);
        tile.setBackground(tileBackground(d, 18));
        tile.setFocusable(true);
        tile.setClickable(true);
        ImageView img = new ImageView(this);
        img.setImageResource(icon);
        tile.addView(img, new LinearLayout.LayoutParams(Math.round(20 * d), Math.round(20 * d)));
        TextView label = new TextView(this);
        label.setText(title);
        label.setTextColor(0xFFFFFFFF);
        label.setTextSize(13);
        label.setSingleLine(true);
        label.setPadding(Math.round(8 * d), 0, 0, 0);
        tile.addView(label);
        tile.setOnClickListener(v -> open(target, fallback));
        GridLayout.LayoutParams lp = new GridLayout.LayoutParams(GridLayout.spec(GridLayout.UNDEFINED), GridLayout.spec(GridLayout.UNDEFINED, 1f));
        lp.width = 0;
        lp.height = Math.round(56 * d);
        int m = Math.round(5 * d);
        lp.setMargins(m, m, m, m);
        grid.addView(tile, lp);
    }

    private void open(Intent target) {
        open(target, null);
    }

    /** TCL's own settings panel (Sound, Picture...): its settings service, told which page with the Type extra. */
    private static Intent tclPanel(String type) {
        return new Intent("com.tcl.settings.SHOW_WINDOW")
                .setClassName("com.android.tv.settings", "com.tcl.settings.ShowWindowService")
                .putExtra("Type", type)
                .putExtra("exitStartGoogleSettings", false);   // Back closes the panel instead of opening Settings
    }

    /** The TV Settings page itself; the fallback is the stock action when this firmware lacks the page. */
    private static Intent tv(String activity) {
        return new Intent().setClassName("com.android.tv.settings", activity);
    }

    private void open(Intent target, Intent fallback) {
        try {
            if (target.getAction() != null && target.getComponent() != null
                    && target.getComponent().getClassName().endsWith("ShowWindowService")) {
                // TCL's panel only takes keys if it opens after this tray has gone: close first, start a moment later.
                android.content.Context app = getApplicationContext();
                finish();
                new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(() -> {
                    try {
                        if (app.startService(target) == null) throw new ActivityNotFoundException();
                    } catch (ActivityNotFoundException | SecurityException | IllegalStateException e) {
                        if (fallback != null) app.startActivity(fallback.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                    }
                }, 350);
                return;
            } else {
                startActivity(target.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            }
        } catch (ActivityNotFoundException | SecurityException | IllegalStateException e) {
            try {
                if (fallback == null) throw e;
                startActivity(fallback.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            } catch (ActivityNotFoundException | SecurityException | IllegalStateException e2) {
                Toast.makeText(this, R.string.not_available, Toast.LENGTH_SHORT).show();
            }
        }
        finish();
    }

    /** Settings pressed again while the panel is up. */
    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        finish();
    }

    /** Anything else taking the screen (Home, an app, a screensaver) closes the panel. */
    @Override
    @SuppressWarnings("deprecation")
    protected void onPause() {
        super.onPause();
        finish();
        overridePendingTransition(0, 0);
    }
}
