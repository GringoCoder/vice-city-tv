package com.gringocoder.vicecity;

import android.app.Activity;
import android.app.Notification;
import android.app.PendingIntent;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.service.notification.StatusBarNotification;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.GridLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextClock;
import android.widget.TextView;
import android.widget.Toast;

import java.util.List;

/**
 * The quick tray, opened by the remote's Settings button over whatever is on screen: date and time, eight
 * shortcuts to the TV's settings pages, and the TV's notifications with Clear all. Home dims behind it,
 * Settings pressed again or Back closes it, and anything else taking the screen closes it too.
 */
public final class TrayActivity extends Activity {
    private static final String TV_SETTINGS = "com.android.tv.settings";

    private float density;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        density = getResources().getDisplayMetrics().density;
        int screenWidth = getResources().getDisplayMetrics().widthPixels;

        FrameLayout scrim = new FrameLayout(this);
        scrim.setBackgroundColor(0x99000000);
        scrim.setOnClickListener(v -> finish());

        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(22), dp(22), dp(22), dp(22));
        GradientDrawable background = new GradientDrawable();
        background.setColor(0xF21C222D);
        background.setCornerRadius(dp(28));
        background.setStroke(Math.max(1, dp(1)), 0x22FFFFFF);
        panel.setBackground(background);
        FrameLayout.LayoutParams panelParams = new FrameLayout.LayoutParams(Math.round(screenWidth * 0.32f),
                ViewGroup.LayoutParams.MATCH_PARENT, Gravity.END);
        panelParams.setMargins(0, dp(16), dp(20), dp(16));
        scrim.addView(panel, panelParams);

        panel.addView(header());

        GridLayout grid = new GridLayout(this);
        grid.setColumnCount(2);
        LinearLayout.LayoutParams gridParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        gridParams.topMargin = dp(18);
        panel.addView(grid, gridParams);

        tile(grid, R.drawable.ic_saver, "Screensaver", new Page(new Intent().setClassName("com.android.systemui", "com.android.systemui.Somnambulator")));
        tile(grid, R.drawable.ic_wifi, "Network", new Page(new Intent(Settings.ACTION_WIFI_SETTINGS)));
        tile(grid, R.drawable.ic_account, "Accounts",
                new Page(tvSettings("com.google.android.tv.settings.AccountActivity"), new Intent(Settings.ACTION_SYNC_SETTINGS)));
        tile(grid, R.drawable.ic_bluetooth, "Bluetooth",
                new Page(tvSettings("com.tcl.settings.accessories.AccessoriesActivity"), new Intent(Settings.ACTION_BLUETOOTH_SETTINGS)));
        tile(grid, R.drawable.ic_sound, "Sound",
                new Page(tclPanel("sound"), tvSettings("com.android.tv.settings.device.displaysound.DisplaySoundActivity")));
        tile(grid, R.drawable.ic_tv, "Picture",
                new Page(tclPanel("picture"), tvSettings("com.android.tv.settings.device.displaysound.DisplaySoundActivity")));
        tile(grid, R.drawable.ic_widgets, "Apps", new Page(new Intent(Settings.ACTION_MANAGE_APPLICATIONS_SETTINGS)));
        tile(grid, R.drawable.ic_gear, "Settings", new Page(new Intent(Settings.ACTION_SETTINGS)));

        ScrollView scroll = new ScrollView(this);
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(list);
        LinearLayout.LayoutParams scrollParams = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        scrollParams.topMargin = dp(14);
        panel.addView(scroll, scrollParams);
        notifications(list);

        setContentView(scrim);
        grid.getChildAt(1).requestFocus();   // Network, the one most often wanted
    }

    /** Settings pressed again while the tray is up. */
    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        finish();
    }

    /** Anything else taking the screen closes the tray. */
    @Override
    protected void onPause() {
        super.onPause();
        finish();
        overridePendingTransition(0, 0);
    }

    // ---------------------------------------------------------------- pieces

    private LinearLayout header() {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout when = new LinearLayout(this);
        when.setOrientation(LinearLayout.VERTICAL);
        when.addView(clock("EEE, MMM d", 13, 0xB3FFFFFF, false));
        when.addView(clock("HH:mm", 26, 0xFFFFFFFF, true));
        row.addView(when, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        return row;
    }

    private TextClock clock(String format, int sp, int color, boolean bold) {
        TextClock c = new TextClock(this);
        c.setFormat12Hour(format.equals("HH:mm") ? "h:mm a" : format);
        c.setFormat24Hour(format);
        c.setTextSize(sp);
        c.setTextColor(color);
        if (bold) c.setTypeface(Typeface.DEFAULT_BOLD);
        return c;
    }

    private void tile(GridLayout grid, int icon, String title, Page page) {
        LinearLayout tile = new LinearLayout(this);
        tile.setGravity(Gravity.CENTER_VERTICAL);
        tile.setPadding(dp(12), 0, dp(6), 0);
        tile.setBackground(tileBackground(18));
        tile.setFocusable(true);
        tile.setClickable(true);
        ImageView image = new ImageView(this);
        image.setImageResource(icon);
        tile.addView(image, new LinearLayout.LayoutParams(dp(20), dp(20)));
        TextView label = new TextView(this);
        label.setText(title);
        label.setTextColor(0xFFFFFFFF);
        label.setTextSize(13);
        label.setSingleLine(true);
        label.setPadding(dp(8), 0, 0, 0);
        tile.addView(label);
        tile.setOnClickListener(v -> open(page));
        GridLayout.LayoutParams params = new GridLayout.LayoutParams(GridLayout.spec(GridLayout.UNDEFINED), GridLayout.spec(GridLayout.UNDEFINED, 1f));
        params.width = 0;
        params.height = dp(56);
        params.setMargins(dp(5), dp(5), dp(5), dp(5));
        grid.addView(tile, params);
    }

    private StateListDrawable tileBackground(int radiusDp) {
        GradientDrawable focused = new GradientDrawable();
        focused.setColor(0x4DFFFFFF);
        focused.setCornerRadius(dp(radiusDp));
        focused.setStroke(dp(2), 0xFFFFFFFF);
        GradientDrawable rest = new GradientDrawable();
        rest.setColor(0x1FFFFFFF);
        rest.setCornerRadius(dp(radiusDp));
        StateListDrawable states = new StateListDrawable();
        states.addState(new int[] {android.R.attr.state_focused}, focused);
        states.addState(new int[] {}, rest);
        return states;
    }

    private void notifications(LinearLayout list) {
        List<StatusBarNotification> items = TrayNotifications.current();
        if (items.isEmpty()) {
            TextView none = new TextView(this);
            none.setText("No notifications");
            none.setTextColor(0x80FFFFFF);
            none.setTextSize(13);
            none.setPadding(dp(8), dp(8), 0, 0);
            list.addView(none);
            return;
        }
        for (StatusBarNotification n : items) {
            Bundle extras = n.getNotification().extras;
            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setPadding(dp(14), dp(10), dp(14), dp(10));
            card.setBackground(tileBackground(18));
            card.setFocusable(true);
            card.setClickable(true);
            TextView title = new TextView(this);
            title.setText(extras.getCharSequence(Notification.EXTRA_TITLE));
            title.setTextColor(0xFFFFFFFF);
            title.setTextSize(14);
            title.setSingleLine(true);
            card.addView(title);
            TextView body = new TextView(this);
            body.setText(extras.getCharSequence(Notification.EXTRA_TEXT));
            body.setTextColor(0xB3FFFFFF);
            body.setTextSize(12);
            body.setMaxLines(3);
            body.setEllipsize(TextUtils.TruncateAt.END);
            card.addView(body);
            card.setOnClickListener(v -> {
                try {
                    PendingIntent tap = n.getNotification().contentIntent;
                    if (tap != null) tap.send();
                } catch (PendingIntent.CanceledException e) {
                    Toast.makeText(this, "Not available", Toast.LENGTH_SHORT).show();
                }
                finish();
            });
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            params.bottomMargin = dp(8);
            list.addView(card, params);
        }
        TextView clear = new TextView(this);
        clear.setText("Clear all");
        clear.setTextColor(0xFFFFFFFF);
        clear.setTextSize(13);
        clear.setGravity(Gravity.CENTER);
        clear.setBackground(tileBackground(18));
        clear.setFocusable(true);
        clear.setClickable(true);
        clear.setOnClickListener(v -> {
            TrayNotifications.clearAll();
            finish();
        });
        list.addView(clear, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(48)));
    }

    // ---------------------------------------------------------------- opening a page

    /** A settings page: the intent to try first and one to fall back on where the first does not exist. */
    private static final class Page {
        final Intent first;
        final Intent fallback;

        Page(Intent first) {
            this(first, null);
        }

        Page(Intent first, Intent fallback) {
            this.first = first;
            this.fallback = fallback;
        }
    }

    private static Intent tvSettings(String activity) {
        return new Intent().setClassName(TV_SETTINGS, activity);
    }

    /**
     * TCL's own settings panels (Sound, Picture): its settings service, told which one with the Type extra.
     * exitStartGoogleSettings=false makes Back close the panel instead of opening the Settings app.
     */
    private static Intent tclPanel(String type) {
        return new Intent("com.tcl.settings.SHOW_WINDOW")
                .setClassName(TV_SETTINGS, "com.tcl.settings.ShowWindowService")
                .putExtra("Type", type)
                .putExtra("exitStartGoogleSettings", false);
    }

    private void open(Page page) {
        Context app = getApplicationContext();
        boolean service = page.first.getComponent() != null
                && page.first.getComponent().getClassName().endsWith("ShowWindowService");
        if (service) {
            // The panel only takes keys if it opens after this tray is gone: close first, start a moment later.
            finish();
            new Handler(Looper.getMainLooper()).postDelayed(() -> {
                try {
                    if (app.startService(page.first) == null) throw new ActivityNotFoundException();
                } catch (ActivityNotFoundException | SecurityException | IllegalStateException e) {
                    if (!launch(app, page.fallback)) notAvailable(app);
                }
            }, 350);
            return;
        }
        if (!launch(app, page.first) && !launch(app, page.fallback)) notAvailable(app);
        finish();
    }

    private boolean launch(Context context, Intent intent) {
        if (intent == null) return false;
        try {
            context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            return true;
        } catch (ActivityNotFoundException | SecurityException e) {
            return false;
        }
    }

    private void notAvailable(Context context) {
        Toast.makeText(context, "Not available on this TV", Toast.LENGTH_SHORT).show();
    }

    private int dp(int value) {
        return Math.round(value * density);
    }
}
