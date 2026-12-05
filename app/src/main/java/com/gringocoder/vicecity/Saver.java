package com.gringocoder.vicecity;

import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.BitmapDrawable;
import android.os.Handler;
import android.os.Looper;
import android.service.dreams.DreamService;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextClock;

import java.io.File;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * The screensaver: the clock, top left, over every picture in the wallpaper pack in turn. Right shows the
 * next picture; only Back leaves.
 */
public final class Saver extends DreamService {
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final ExecutorService decoder = Executors.newSingleThreadExecutor();
    private ImageView picture;
    private List<File> pack;
    private File shown;
    private long seconds;
    private int dim;
    private boolean running;

    private final Runnable next = new Runnable() {
        @Override
        public void run() {
            showNext();
            handler.postDelayed(this, seconds * 1000);
        }
    };

    @Override
    public void onAttachedToWindow() {
        super.onAttachedToWindow();
        setInteractive(true);   // keys come to dispatchKeyEvent instead of waking the TV
        setFullscreen(true);

        float d = getResources().getDisplayMetrics().density;
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Color.BLACK);
        picture = new ImageView(this);
        picture.setScaleType(ImageView.ScaleType.CENTER_CROP);
        root.addView(picture, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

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
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP | Gravity.START);
        lp.setMargins(Math.round(56 * d), Math.round(36 * d), 0, 0);
        root.addView(clock, lp);
        setContentView(root);

        Config config = Config.load(this);
        pack = Photos.list(config.wallpapers());
        seconds = Math.max(3, config.number("screensaver_seconds", 10));
        dim = config.number("photo_dim", 0);
    }

    @Override
    public void onDreamingStarted() {
        super.onDreamingStarted();
        running = true;
        showNext();
        handler.postDelayed(next, seconds * 1000);
    }

    @Override
    public void onDreamingStopped() {
        running = false;
        handler.removeCallbacksAndMessages(null);
        super.onDreamingStopped();
    }

    @Override
    public void onDetachedFromWindow() {
        running = false;
        handler.removeCallbacksAndMessages(null);
        decoder.shutdownNow();
        super.onDetachedFromWindow();
    }

    private void showNext() {
        final File file = Photos.pick(pack, shown);
        if (file == null) return;
        shown = file;
        DisplayMetrics dm = getResources().getDisplayMetrics();
        decoder.execute(() -> {
            Bitmap bitmap = Photos.decode(file, dm.widthPixels, dm.heightPixels, dim);
            handler.post(() -> {
                if (bitmap == null || !running) return;
                picture.setImageDrawable(new BitmapDrawable(getResources(), bitmap));
            });
        });
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        int key = event.getKeyCode();
        if (key == KeyEvent.KEYCODE_BACK) {
            if (event.getAction() == KeyEvent.ACTION_UP) finish();
            return true;
        }
        boolean arrow = key == KeyEvent.KEYCODE_DPAD_RIGHT || key == KeyEvent.KEYCODE_DPAD_LEFT
                || key == KeyEvent.KEYCODE_DPAD_UP || key == KeyEvent.KEYCODE_DPAD_DOWN
                || key == KeyEvent.KEYCODE_DPAD_CENTER || key == KeyEvent.KEYCODE_ENTER;
        if (arrow) {
            if (key == KeyEvent.KEYCODE_DPAD_RIGHT && event.getAction() == KeyEvent.ACTION_DOWN && event.getRepeatCount() == 0) {
                handler.removeCallbacks(next);
                showNext();
                handler.postDelayed(next, seconds * 1000);
            }
            return true;
        }
        return super.dispatchKeyEvent(event);
    }
}
