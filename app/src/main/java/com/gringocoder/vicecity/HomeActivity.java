package com.gringocoder.vicecity;

import android.app.Activity;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.media.MediaPlayer;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.os.SystemClock;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextClock;
import android.widget.TextView;
import android.widget.VideoView;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * The home screen: a clock, a row of white app logos, and a photo behind them. When the TV wakes it plays
 * a sequence: an intro video, then a random photo for a few seconds, then a muted video that loops behind
 * Home, each step crossfaded into the next. Layers, bottom to top: background video, photo, the clock and
 * logos, then (during the intro only) the intro video and a copy of the photo that fades in over it.
 */
public final class HomeActivity extends Activity {
    private static final long WAKE_WINDOW_MS = 8000;       // Home must be in front this soon after the TV wakes
    private static final long DUPLICATE_WINDOW_MS = 10000;  // the late SCREEN_ON after a resume is ignored
    private static final int FADE_MS = 800;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private final Runnable startBackground = this::startBackgroundVideo;

    private Config config;
    private float density;
    private FrameLayout root;
    private ImageView photo;
    private LinearLayout row;
    private VideoView background;
    private Intro intro;
    private ImageView cover;

    private boolean resumed;
    private boolean pausedByScreenOff;
    private boolean photoPhase;      // woken: the photo is on screen before the video starts
    private long wakeAt = -1;        // uptime of a wake that Home has not played yet
    private long sequenceAt = -1;    // uptime of the last sequence
    private File shown;
    private int photoGeneration;

    private final BroadcastReceiver screenOn = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            // SCREEN_ON can arrive a second or more after the panel lights; a resume has usually played it already.
            if (sequenceAt >= 0 && SystemClock.uptimeMillis() - sequenceAt < DUPLICATE_WINDOW_MS) return;
            pausedByScreenOff = false;
            wakeAt = SystemClock.uptimeMillis();
            maybeWake();
        }
    };

    // ---------------------------------------------------------------- lifecycle

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        config = Config.load(this);
        density = getResources().getDisplayMetrics().density;

        root = new FrameLayout(this);
        root.setBackgroundColor(Color.BLACK);
        photo = new ImageView(this);
        photo.setScaleType(ImageView.ScaleType.CENTER_CROP);
        root.addView(photo, match());
        root.addView(buildUi(), match());
        setContentView(root);

        IntentFilter filter = new IntentFilter(Intent.ACTION_SCREEN_ON);
        if (Build.VERSION.SDK_INT >= 33) registerReceiver(screenOn, filter, Context.RECEIVER_NOT_EXPORTED);
        else registerReceiver(screenOn, filter);

        if (state == null) wakeAt = SystemClock.uptimeMillis();   // the first Home after boot counts as a wake
        showRandomPhoto();
        loadApps();
    }

    @Override
    protected void onResume() {
        super.onResume();
        resumed = true;
        config = Config.load(this);
        if (pausedByScreenOff) {
            pausedByScreenOff = false;
            wakeAt = SystemClock.uptimeMillis();
        }
        maybeWake();
        if (intro == null && !photoPhase) ensureBackground();
    }

    @Override
    protected void onPause() {
        super.onPause();
        resumed = false;
        PowerManager power = getSystemService(PowerManager.class);
        pausedByScreenOff = power != null && !power.isInteractive();
        if (background != null) background.pause();
        if (intro != null) intro.skip();   // never leave the intro, or its photo layer, over Home
    }

    @Override
    protected void onDestroy() {
        unregisterReceiver(screenOn);
        handler.removeCallbacksAndMessages(null);
        worker.shutdownNow();
        if (background != null) background.stopPlayback();
        super.onDestroy();
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (keyCode == KeyEvent.KEYCODE_BACK) return true;   // Home is the bottom of the stack
        if (keyCode == KeyEvent.KEYCODE_SETTINGS && event.getRepeatCount() == 0) {
            openTray();   // the remote's Settings key, for a TV where the key service is not running
            return true;
        }
        return super.onKeyDown(keyCode, event);
    }

    // ---------------------------------------------------------------- the wake sequence

    private void maybeWake() {
        if (!resumed || wakeAt < 0) return;
        boolean recent = SystemClock.uptimeMillis() - wakeAt < WAKE_WINDOW_MS;
        wakeAt = -1;
        if (recent) playWakeSequence();
    }

    private void playWakeSequence() {
        sequenceAt = SystemClock.uptimeMillis();
        config = Config.load(this);
        stopBackground();
        showRandomPhoto();
        File introFile = config.file(config.text("intro", ""));
        File backgroundFile = config.file(config.text("background_video", ""));
        final boolean hasBackground = backgroundFile != null && backgroundFile.isFile();
        photoPhase = hasBackground;
        final long photoMs = Math.max(1, config.number("photo_seconds", 3)) * 1000L;

        if (introFile != null && introFile.isFile()) {
            intro = new Intro(this);
            root.addView(intro, match());
            intro.play(introFile, this::fadePhotoOverIntro, () -> {
                root.removeView(intro);
                intro = null;
                fadeAwayCover();
                if (hasBackground) handler.postDelayed(startBackground, photoMs);   // the photo holds, then the video
            });
        } else if (hasBackground) {
            handler.postDelayed(startBackground, photoMs);
        }
    }

    /** The photo, drawn above the intro video, fades in over its last moments. */
    private void fadePhotoOverIntro() {
        Drawable current = photo.getDrawable();
        if (current == null) return;
        if (cover != null) root.removeView(cover);
        cover = new ImageView(this);
        cover.setScaleType(ImageView.ScaleType.CENTER_CROP);
        cover.setImageDrawable(current);
        cover.setAlpha(0f);
        root.addView(cover, match());
        cover.animate().alpha(1f).setDuration(FADE_MS);
    }

    /** The intro is gone: the photo layer fades out, so the clock and logos come in over the same photo. */
    private void fadeAwayCover() {
        final ImageView layer = cover;
        if (layer == null) return;
        cover = null;
        layer.animate().cancel();
        layer.animate().alpha(0f).setDuration(600).withEndAction(() -> root.removeView(layer));
    }

    private void ensureBackground() {
        if (background != null) {
            background.start();
            return;
        }
        File file = config.file(config.text("background_video", ""));
        if (file != null && file.isFile()) startBackgroundVideo();
    }

    /** The video goes under the photo; at its first frame the photo fades away to reveal it. */
    private void startBackgroundVideo() {
        photoPhase = false;
        File file = config.file(config.text("background_video", ""));
        if (!resumed || background != null || file == null || !file.isFile()) return;
        background = new VideoView(this);
        root.addView(background, 0, match());
        background.setOnPreparedListener(player -> {
            player.setVolume(0f, 0f);
            player.setLooping(true);
            player.setOnInfoListener((p, what, extra) -> {
                if (what == MediaPlayer.MEDIA_INFO_VIDEO_RENDERING_START) {
                    photo.animate().alpha(0f).setDuration(FADE_MS + 100)
                            .withEndAction(() -> photo.setVisibility(View.INVISIBLE));
                }
                return false;
            });
        });
        background.setOnErrorListener((p, what, extra) -> true);   // a file the TV cannot play leaves the photo up
        background.setVideoPath(file.getPath());
        background.start();
    }

    private void stopBackground() {
        handler.removeCallbacks(startBackground);
        if (background != null) {
            background.stopPlayback();
            root.removeView(background);
            background = null;
        }
        photo.animate().cancel();
        photo.setAlpha(1f);
        photo.setVisibility(View.VISIBLE);
    }

    private void showRandomPhoto() {
        final File file = Photos.pick(Photos.list(config.wallpapers()), shown);
        if (file == null) return;
        shown = file;
        final int generation = ++photoGeneration;
        final DisplayMetrics dm = getResources().getDisplayMetrics();
        final int dim = config.number("photo_dim", 0);
        worker.execute(() -> {
            Bitmap bitmap = Photos.decode(file, dm.widthPixels, dm.heightPixels, dim);
            handler.post(() -> {
                if (bitmap == null || generation != photoGeneration || isDestroyed()) return;
                photo.setImageDrawable(new BitmapDrawable(getResources(), bitmap));
            });
        });
    }

    // ---------------------------------------------------------------- the screen

    private View buildUi() {
        FrameLayout ui = new FrameLayout(this);

        LinearLayout clock = new LinearLayout(this);
        clock.setOrientation(LinearLayout.VERTICAL);
        TextClock time = new TextClock(this);
        time.setFormat24Hour("HH:mm");
        time.setFormat12Hour("h:mm");
        time.setTextColor(Color.WHITE);
        time.setTextSize(64);
        time.setTypeface(Typeface.create("sans-serif-thin", Typeface.NORMAL));
        time.setIncludeFontPadding(false);
        TextClock date = new TextClock(this);
        date.setFormat24Hour("EEEE d MMMM");
        date.setFormat12Hour("EEEE d MMMM");
        date.setAllCaps(true);
        date.setLetterSpacing(0.15f);
        date.setTextColor(0xCCFFFFFF);
        date.setTextSize(14);
        clock.addView(time);
        clock.addView(date);
        FrameLayout.LayoutParams clockParams = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP | Gravity.START);
        clockParams.setMargins(dp(56), dp(36), 0, 0);
        ui.addView(clock, clockParams);

        ImageView gear = new ImageView(this);
        gear.setImageResource(R.drawable.ic_gear);
        gear.setPadding(dp(12), dp(12), dp(12), dp(12));
        gear.setBackground(spotlight(48));
        gear.setFocusable(true);
        gear.setClickable(true);
        gear.setContentDescription("Quick settings");
        gear.setOnClickListener(v -> openTray());
        FrameLayout.LayoutParams gearParams = new FrameLayout.LayoutParams(dp(48), dp(48), Gravity.TOP | Gravity.END);
        gearParams.setMargins(0, dp(36), dp(56), 0);
        ui.addView(gear, gearParams);

        row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER);
        FrameLayout.LayoutParams rowParams = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM);
        rowParams.bottomMargin = dp(60);
        ui.addView(row, rowParams);
        return ui;
    }

    /** The logos are built off the main thread (whitening an icon is a few milliseconds each). */
    private void loadApps() {
        final List<String> packages = config.apps();
        worker.execute(() -> {
            final PackageManager pm = getPackageManager();
            final List<Object[]> found = new ArrayList<>();
            for (String pkg : packages) {
                Drawable logo = Logos.load(this, pkg);
                if (logo == null) continue;
                String label = pkg;
                try {
                    label = String.valueOf(pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)));
                } catch (PackageManager.NameNotFoundException e) {
                    // keep the package name
                }
                found.add(new Object[] {pkg, logo, label});
            }
            handler.post(() -> {
                if (isDestroyed()) return;
                row.removeAllViews();
                for (Object[] app : found) row.addView(tile((String) app[0], (Drawable) app[1], (String) app[2]));
                if (row.getChildCount() > 0) row.getChildAt(0).requestFocus();
            });
        });
    }

    private View tile(final String pkg, Drawable logo, String name) {
        FrameLayout tile = new FrameLayout(this);
        tile.setFocusable(true);
        tile.setClickable(true);
        tile.setBackground(spotlight(140));
        ImageView icon = new ImageView(this);
        icon.setImageDrawable(logo);
        tile.addView(icon, new FrameLayout.LayoutParams(dp(76), dp(76), Gravity.CENTER));
        final TextView label = new TextView(this);
        label.setText(name);
        label.setTextColor(Color.WHITE);
        label.setTextSize(15);
        label.setAlpha(0f);
        label.setSingleLine(true);
        tile.addView(label, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL));
        tile.setOnFocusChangeListener((v, focused) -> {
            v.animate().scaleX(focused ? 1.2f : 1f).scaleY(focused ? 1.2f : 1f).setDuration(180);
            label.animate().alpha(focused ? 1f : 0f).setDuration(180);
        });
        tile.setOnClickListener(v -> {
            Intent launch = Logos.launchIntent(getPackageManager(), pkg);
            if (launch != null) startActivity(launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        });
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(dp(140), dp(150));
        params.setMargins(dp(20), 0, dp(20), 0);
        tile.setLayoutParams(params);
        return tile;
    }

    /** A soft round glow behind whatever has focus, nothing otherwise. */
    private StateListDrawable spotlight(int sizeDp) {
        GradientDrawable glow = new GradientDrawable();
        glow.setGradientType(GradientDrawable.RADIAL_GRADIENT);
        glow.setGradientRadius(dp(sizeDp) / 2f);
        glow.setColors(new int[] {0x55FFFFFF, 0x00FFFFFF});
        glow.setShape(GradientDrawable.OVAL);
        StateListDrawable states = new StateListDrawable();
        states.addState(new int[] {android.R.attr.state_focused}, glow);
        states.addState(new int[] {}, new GradientDrawable());
        return states;
    }

    private void openTray() {
        startActivity(new Intent(this, TrayActivity.class));
    }

    private int dp(int value) {
        return Math.round(value * density);
    }

    private static FrameLayout.LayoutParams match() {
        return new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
    }

    // ---------------------------------------------------------------- the intro layer

    /** The intro video on black. It ends when it finishes, fails, takes too long, or any key is pressed. */
    private static final class Intro extends FrameLayout {
        private final VideoView video;
        private Runnable done;
        private boolean finished;

        Intro(Context context) {
            super(context);
            setBackgroundColor(Color.BLACK);
            setFocusable(true);
            setFocusableInTouchMode(true);
            video = new VideoView(context);
            addView(video, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT, Gravity.CENTER));
        }

        /** nearEnd runs a moment before the last frame so the caller can fade the next picture in over the video. */
        void play(File file, Runnable nearEnd, Runnable onDone) {
            done = onDone;
            video.setOnPreparedListener(player -> {
                int length = player.getDuration();
                postDelayed(() -> {
                    if (!finished) nearEnd.run();
                }, Math.max(0, length - FADE_MS));
                postDelayed(this::finish, length + 2000L);   // whatever interrupts the video, the intro still ends
            });
            video.setOnCompletionListener(player -> finish());
            video.setOnErrorListener((player, what, extra) -> {
                finish();
                return true;
            });
            video.setVideoPath(file.getPath());
            requestFocus();
            video.start();
        }

        void skip() {
            video.stopPlayback();
            finish();
        }

        private void finish() {
            if (finished) return;
            finished = true;
            Runnable callback = done;
            done = null;
            if (callback != null) callback.run();
        }

        @Override
        public boolean onKeyDown(int keyCode, KeyEvent event) {
            skip();
            return true;
        }
    }
}
