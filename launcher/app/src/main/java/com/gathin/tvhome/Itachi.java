package com.gathin.tvhome;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.view.View;
import android.view.animation.DecelerateInterpolator;

import org.json.JSONObject;

import java.io.File;
import java.util.Calendar;
import java.util.Random;

/**
 * This TV's own look (local branch my-tv, never upstream): white logo tiles, rolling clock seconds, Itachi's eyes
 * that follow the focused app on the Itachi wallpaper, and a Sharingan that spins when the TV wakes. Every switch
 * is a theme key and off when the theme leaves it out.
 */
final class Itachi {

    final boolean whiteLogos, secondsDial, wakeSharingan;
    /** File name in the theme's wallpapers/ whose eyes the overlay animates; empty is off. */
    final String eyesWallpaper;
    /** File in the theme folder on the TV (Config.dir) played full screen when the TV wakes; empty is off. */
    final String wakeVideo;
    /** File beside it that loops, muted, behind Home once the wake photo has shown for a few seconds; empty is off. */
    final String backgroundVideo;
    /** wallpaper_rotation_seconds: rotate faster than the minutes key allows; 0 leaves the minutes key in charge. */
    final int rotationSeconds;
    /** screensaver_seconds: how long each picture shows behind the clock screensaver; 0 keeps the minutes key. */
    final int screensaverSeconds;

    private Itachi(JSONObject o) {
        whiteLogos = o != null && o.optBoolean("white_logos", false);
        secondsDial = o != null && o.optBoolean("seconds_dial", false);
        wakeSharingan = o != null && o.optBoolean("wake_sharingan", false);
        rotationSeconds = o != null ? Math.max(0, Math.min(3600, o.optInt("wallpaper_rotation_seconds", 0))) : 0;
        backgroundVideo = o != null ? o.optString("background_video", "").trim() : "";
        screensaverSeconds = o != null ? Math.max(0, Math.min(3600, o.optInt("screensaver_seconds", 0))) : 0;
        wakeVideo = o != null ? o.optString("wake_video", "").trim() : "";
        eyesWallpaper = o != null ? o.optString("eyes_wallpaper", "").trim() : "";
    }

    /** True when Home has any wake effect to play. */
    boolean onWake() {
        return wakeSharingan || !wakeVideo.isEmpty() || !backgroundVideo.isEmpty();
    }

    /** From the copy Config.load keeps of the theme, so it also answers before storage is mounted. */
    static Itachi load(Context ctx) {
        return new Itachi(Config.read(new File(ctx.getFilesDir(), Config.FILE_NAME)));
    }

    // ---------------------------------------------------------------- white logos

    /**
     * The app's mark in white with its background removed: the icon's border colour is the background, and every
     * pixel far enough from it becomes white. An icon that is all one colour falls back to its plain silhouette.
     */
    static Drawable whiteLogo(Context ctx, Drawable icon) {
        int n = 320;   // sharp at the tile's size on a 1080p UI, with room for the focus zoom
        Bitmap bmp = Bitmap.createBitmap(n, n, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);
        icon.setBounds(0, 0, n, n);
        icon.draw(c);
        int[] px = new int[n * n];
        bmp.getPixels(px, 0, n, 0, 0, n, n);
        int bg = borderColour(px, n);
        // A gradient background (JioHotstar) has no one colour to remove: keep the near-white pixels instead.
        boolean gradient = bg != 0 && borderSpread(px, n, bg) > 45;
        int[] out = new int[n * n];
        int kept = 0, opaque = 0;
        for (int i = 0; i < px.length; i++) {
            int a = px[i] >>> 24;
            if (a < 128) continue;
            opaque++;
            int p = px[i];
            int d = gradient ? (Math.min(Math.min((p >> 16) & 0xFF, (p >> 8) & 0xFF), p & 0xFF) - 150) * 2 + 48
                    : bg == 0 ? 255 : distance(p, bg);
            int alpha = Math.max(0, Math.min(255, (d - 48) * 4));
            if (alpha > 0) kept++;
            out[i] = (alpha * a / 255) << 24 | 0xFFFFFF;
        }
        // Nothing stood out from the background: the whole icon is the mark.
        if (opaque > 0 && kept < opaque / 30) {
            for (int i = 0; i < px.length; i++) out[i] = (px[i] & 0xFF000000) | 0xFFFFFF;
        } else {
            dropEdgeShapes(out, n);
        }
        bmp.setPixels(out, 0, n, 0, 0, n, n);
        return new BitmapDrawable(ctx.getResources(), bmp);
    }

    /** The commonest opaque colour on the icon's outer ring, or 0 when the ring is transparent (a logo already). */
    private static int borderColour(int[] px, int n) {
        int ring = n / 12, sr = 0, sg = 0, sb = 0, count = 0, total = 0;
        for (int y = 0; y < n; y++) {
            for (int x = 0; x < n; x++) {
                if (x >= ring && x < n - ring && y >= ring && y < n - ring) continue;
                total++;
                int p = px[y * n + x];
                if ((p >>> 24) < 200) continue;
                sr += (p >> 16) & 0xFF; sg += (p >> 8) & 0xFF; sb += p & 0xFF; count++;
            }
        }
        if (count < total / 3) return 0;
        return 0xFF000000 | (sr / count) << 16 | (sg / count) << 8 | (sb / count);
    }

    /**
     * Clears every white shape that touches the icon's edge: leftovers of its background (a corner of a shaded
     * square, hoichoi and Zee5), never the logo, which sits inside the icon's safe zone.
     */
    private static void dropEdgeShapes(int[] out, int n) {
        int[] stack = new int[n * n];
        int top = 0;
        for (int i = 0; i < n; i++) {
            for (int p : new int[]{i, (n - 1) * n + i, i * n, i * n + n - 1}) {
                if ((out[p] >>> 24) > 8) { out[p] = 0; stack[top++] = p; }
            }
        }
        while (top > 0) {
            int p = stack[--top], x = p % n, y = p / n;
            int[] next = {x > 0 ? p - 1 : -1, x < n - 1 ? p + 1 : -1, y > 0 ? p - n : -1, y < n - 1 ? p + n : -1};
            for (int q : next) {
                if (q >= 0 && (out[q] >>> 24) > 8) { out[q] = 0; stack[top++] = q; }
            }
        }
    }

    /**
     * Every mark at the same visual size: draws it (keeping its own aspect), crops to the painted pixels and scales
     * so a wide mark and a square one cover about the same area, within the tile.
     */
    static Drawable evenSize(Context ctx, Drawable d) {
        int n = 320;
        int iw = Math.max(1, d.getIntrinsicWidth()), ih = Math.max(1, d.getIntrinsicHeight());
        float fit = Math.min((float) n / iw, (float) n / ih);
        int w = Math.max(1, Math.round(iw * fit)), h = Math.max(1, Math.round(ih * fit));
        Bitmap src = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        d.setBounds(0, 0, w, h);
        d.draw(new Canvas(src));
        int[] px = new int[w * h];
        src.getPixels(px, 0, w, 0, 0, w, h);
        int x0 = w, y0 = h, x1 = -1, y1 = -1;
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                if ((px[y * w + x] >>> 24) < 40) continue;
                if (x < x0) x0 = x;
                if (x > x1) x1 = x;
                if (y < y0) y0 = y;
                if (y > y1) y1 = y;
            }
        }
        if (x1 < x0) return d;
        int cw = x1 - x0 + 1, ch = y1 - y0 + 1;
        // Same average of width and height for every mark (0.66 of the tile), so a wide wordmark is not dwarfed by a
        // square one, but never wider or taller than 0.96 of it.
        float s = Math.min(0.66f * n / ((cw + ch) / 2f), 0.96f * n / Math.max(cw, ch));
        int ow = Math.max(1, Math.round(cw * s)), oh = Math.max(1, Math.round(ch * s));
        Bitmap out = Bitmap.createBitmap(n, n, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(out);
        android.graphics.Paint p = new android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG);
        c.drawBitmap(src, new android.graphics.Rect(x0, y0, x1 + 1, y1 + 1),
                new android.graphics.Rect((n - ow) / 2, (n - oh) / 2, (n - ow) / 2 + ow, (n - oh) / 2 + oh), p);
        return new BitmapDrawable(ctx.getResources(), out);
    }

    /** Mean distance of the opaque outer-ring pixels from their average colour: large for a gradient. */
    private static int borderSpread(int[] px, int n, int bg) {
        int ring = n / 12;
        long sum = 0;
        int count = 0;
        for (int y = 0; y < n; y++) {
            for (int x = 0; x < n; x++) {
                if (x >= ring && x < n - ring && y >= ring && y < n - ring) continue;
                int p = px[y * n + x];
                if ((p >>> 24) < 200) continue;
                sum += distance(p, bg);
                count++;
            }
        }
        return count == 0 ? 0 : (int) (sum / count);
    }

    private static int distance(int a, int b) {
        int dr = ((a >> 16) & 0xFF) - ((b >> 16) & 0xFF), dg = ((a >> 8) & 0xFF) - ((b >> 8) & 0xFF), db = (a & 0xFF) - (b & 0xFF);
        return (int) Math.sqrt(dr * dr + dg * dg + db * db);
    }

    /**
     * A white logo the owner pushed for this app (theme folder logos/&lt;package&gt;.png), else one drawn for this TV
     * (the weather module card, whose own art is a coloured picture), else null.
     */
    static Drawable logoOverride(Context ctx, String pkg) {
        File dir = Config.dir(ctx);
        if (dir == null) return builtInLogo(ctx, pkg);
        File f = new File(new File(dir, "logos"), pkg + ".png");
        if (!f.isFile() || f.length() > 512 * 1024) return builtInLogo(ctx, pkg);
        Bitmap b = BitmapFactory.decodeFile(f.getPath());
        return b != null ? new BitmapDrawable(ctx.getResources(), b) : builtInLogo(ctx, pkg);
    }

    /** Proper white brand marks (Simple Icons, CC0) for this TV's apps, plus the weather card's own mark. */
    private static final java.util.Map<String, Integer> BRAND = new java.util.HashMap<>();
    static {
        BRAND.put("com.google.android.youtube.tv", R.drawable.logo_youtube);
        BRAND.put("com.netflix.ninja", R.drawable.logo_netflix);
        BRAND.put("com.amazon.amazonvideo.livingroom", R.drawable.logo_primevideo);
        BRAND.put("com.spotify.tv.android", R.drawable.logo_spotify);
        BRAND.put("com.crunchyroll.crunchyroid", R.drawable.logo_crunchyroll);
        BRAND.put("com.formulaone.production", R.drawable.logo_f1);
        BRAND.put("com.android.vending", R.drawable.logo_googleplay);
        BRAND.put("com.tcl.smartalexa", R.drawable.logo_amazonalexa);
        BRAND.put("io.github.sumyabazar1.weather", R.drawable.logo_weather);
    }

    private static Drawable builtInLogo(Context ctx, String pkg) {
        Integer id = BRAND.get(pkg);
        return id != null ? ctx.getDrawable(id) : null;
    }

    // ---------------------------------------------------------------- rolling seconds

    /** Two seconds digits that roll up like a dial each second; ticks only while its window is visible. */
    static final class SecondsDial extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final float cellW, cellH, baseline;
        private int shown = -1, previous = -1;
        private float progress = 1f;
        private boolean ticking;
        private final ValueAnimator roll = ValueAnimator.ofFloat(0f, 1f).setDuration(380);

        private final Runnable tick = new Runnable() {
            @Override public void run() {
                if (!ticking) return;
                int s = Calendar.getInstance().get(Calendar.SECOND);
                if (s != shown) {
                    previous = shown;
                    shown = s;
                    if (previous < 0) {
                        progress = 1f;
                        invalidate();
                    } else {
                        roll.start();
                    }
                }
                postDelayed(this, 1000 - System.currentTimeMillis() % 1000 + 5);
            }
        };

        SecondsDial(Context ctx, float textPx, int colour) {
            super(ctx);
            paint.setTextSize(textPx);
            paint.setColor(colour);
            try {
                paint.setTypeface(UiFont.get(ctx, R.string.font_light));
            } catch (Exception ignored) {
                // the system font is fine
            }
            paint.setFontFeatureSettings("tnum");
            Paint.FontMetrics fm = paint.getFontMetrics();
            cellW = paint.measureText("0");
            cellH = fm.descent - fm.ascent;
            baseline = -fm.ascent;
            roll.setInterpolator(new DecelerateInterpolator(1.6f));
            roll.addUpdateListener(a -> {
                progress = (float) a.getAnimatedValue();
                invalidate();
            });
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        }

        @Override
        protected void onMeasure(int w, int h) {
            setMeasuredDimension((int) Math.ceil(cellW * 2 + 1), (int) Math.ceil(cellH));
        }

        @Override
        protected void onWindowVisibilityChanged(int visibility) {
            super.onWindowVisibilityChanged(visibility);
            boolean run = visibility == VISIBLE;
            if (run == ticking) return;
            ticking = run;
            removeCallbacks(tick);
            if (run) {
                shown = -1;
                post(tick);
            } else {
                roll.cancel();
            }
        }

        @Override
        protected void onDraw(Canvas canvas) {
            if (shown < 0) return;
            canvas.clipRect(0, 0, getWidth(), getHeight());
            for (int i = 0; i < 2; i++) {
                int now = i == 0 ? shown / 10 : shown % 10;
                int before = previous < 0 ? now : (i == 0 ? previous / 10 : previous % 10);
                float x = i * cellW;
                if (now == before || progress >= 1f) {
                    paint.setAlpha(255);
                    canvas.drawText(String.valueOf(now), x, baseline, paint);
                    continue;
                }
                // The old digit leaves upwards as the new one comes up from below: a wheel turning past a window.
                paint.setAlpha(Math.round(255 * (1f - progress)));
                canvas.drawText(String.valueOf(before), x, baseline - progress * cellH, paint);
                paint.setAlpha(Math.round(255 * progress));
                canvas.drawText(String.valueOf(now), x, baseline + (1f - progress) * cellH, paint);
            }
            paint.setAlpha(255);
        }
    }

    // ---------------------------------------------------------------- Itachi's eyes

    /**
     * Over the Itachi wallpaper: each eye's own painted iris, cut out on the PC (tools: eyes_final.py), moves inside
     * the eye towards the focused tile, the hair stays in front, and now and then the lid slides down for a blink.
     * Coordinates are the 1920x1080 picture's, mapped through the wallpaper's CENTER_CROP.
     */
    static final class EyesView extends View {
        // box x, y; iris x, y, r; lid top y, opening half-height; opening centre x, y; tilt in degrees
        private static final int[][] GEO = {{559, 323, 684, 426, 26, 402, 25, 663, 427, 27}, {843, 254, 1005, 381, 39, 353, 33, 975, 386, -5}};
        /** Each lid's skin, sampled from just above the eye (eyes_v6.py). */
        private static final int[] SKIN = {0xFF443335, 0xFF362529};
        private final Paint lidPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private static final int[][] RES = {
                {R.drawable.itachi_eye0_plate, R.drawable.itachi_eye0_iris, R.drawable.itachi_eye0_hair, R.drawable.itachi_eye0_mask},
                {R.drawable.itachi_eye1_plate, R.drawable.itachi_eye1_iris, R.drawable.itachi_eye1_hair, R.drawable.itachi_eye1_mask}};
        private final Bitmap[][] bmp = new Bitmap[2][4];
        private final Paint paint = new Paint(Paint.FILTER_BITMAP_FLAG);
        private final Paint maskPaint = new Paint(Paint.FILTER_BITMAP_FLAG);
        private final Random random = new Random();
        private float gx, gy, fromX, fromY, toX, toY, blink;
        private boolean showing, running;
        private final ValueAnimator gaze = ValueAnimator.ofFloat(0f, 1f).setDuration(320);
        private final ValueAnimator lid = ValueAnimator.ofFloat(0f, 1f, 0f).setDuration(240);
        private final Runnable nextBlink = new Runnable() {
            @Override public void run() {
                if (!running || !showing) return;
                lid.start();
                // Now and then a double blink, as people do.
                long next = random.nextInt(6) == 0 ? 320 : 2500 + random.nextInt(4500);
                postDelayed(this, next);
            }
        };

        EyesView(Context ctx) {
            super(ctx);
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inScaled = false;
            for (int e = 0; e < 2; e++) for (int k = 0; k < 4; k++) bmp[e][k] = BitmapFactory.decodeResource(getResources(), RES[e][k], o);
            maskPaint.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.DST_IN));
            gaze.setInterpolator(new DecelerateInterpolator(1.4f));
            gaze.addUpdateListener(a -> {
                float t = (float) a.getAnimatedValue();
                gx = fromX + (toX - fromX) * t;
                gy = fromY + (toY - fromY) * t;
                invalidate();
            });
            lid.addUpdateListener(a -> {
                blink = (float) a.getAnimatedValue();
                invalidate();
            });
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
            setVisibility(GONE);
        }

        /** The wallpaper now on screen; the eyes show only over their own picture. */
        void wallpaperShown(boolean ours) {
            showing = ours;
            setVisibility(ours ? VISIBLE : GONE);
            schedule();
        }

        void setRunning(boolean run) {
            running = run;
            schedule();
        }

        private void schedule() {
            removeCallbacks(nextBlink);
            if (running && showing) postDelayed(nextBlink, 1500 + random.nextInt(2500));
            else lid.cancel();
        }

        private float scale() {
            return Math.max(getWidth() / 1920f, getHeight() / 1080f);
        }

        /** Looks towards a point on screen (the focused tile's centre). */
        void lookAt(float x, float y) {
            if (getWidth() == 0) return;
            float s = scale();
            float ix = (x - (getWidth() - 1920 * s) / 2f) / s, iy = (y - (getHeight() - 1080 * s) / 2f) / s;
            // Both eyes aim from the point between them, so they move together.
            float tx = clamp((ix - 840f) / 720f), ty = clamp((iy - 400f) / 420f);
            if (Math.abs(tx - toX) < 0.01f && Math.abs(ty - toY) < 0.01f) return;
            fromX = gx;
            fromY = gy;
            toX = tx;
            toY = ty;
            gaze.cancel();
            gaze.start();
        }

        private static float clamp(float v) {
            return Math.max(-1f, Math.min(1f, v));
        }

        @Override
        protected void onDraw(Canvas canvas) {
            float s = scale();
            canvas.save();
            canvas.translate((getWidth() - 1920 * s) / 2f, (getHeight() - 1080 * s) / 2f);
            canvas.scale(s, s);
            for (int e = 0; e < 2; e++) {
                int[] g = GEO[e];
                Bitmap plate = bmp[e][0];
                float bx = g[0], by = g[1], r = g[4];
                int layer = canvas.saveLayer(bx, by, bx + plate.getWidth(), by + plate.getHeight(), null);
                canvas.drawBitmap(plate, bx, by, paint);
                canvas.drawBitmap(bmp[e][1], bx + gx * r * 0.42f, by + gy * r * 0.18f, paint);
                if (blink > 0f) {
                    // The lid: skin coming down from the top of the opening along the eye's own tilt, its edge a
                    // dark lash line. The opening mask below trims it to the eye's shape.
                    float cx = g[7], cy = g[8], ry = g[6];
                    float edge = cy - ry - 2f + blink * (2f * ry + 4f);
                    canvas.save();
                    canvas.rotate(g[9], cx, cy);
                    lidPaint.setShader(null);
                    lidPaint.setColor(SKIN[e]);
                    canvas.drawRect(cx - 160f, cy - ry - 60f, cx + 160f, edge, lidPaint);
                    lidPaint.setShader(new android.graphics.LinearGradient(0, edge - 6f, 0, edge,
                            SKIN[e], 0xFF0C0608, Shader.TileMode.CLAMP));
                    canvas.drawRect(cx - 160f, edge - 6f, cx + 160f, edge, lidPaint);
                    canvas.restore();
                }
                canvas.drawBitmap(bmp[e][2], bx, by, paint);
                canvas.drawBitmap(bmp[e][3], bx, by, maskPaint);
                canvas.restoreToCount(layer);
            }
            canvas.restore();
        }
    }

    // ---------------------------------------------------------------- wake Sharingan

    /** A full-screen Sharingan that grows, spins and fades over the darkened Home, then removes itself. */
    /** The intro video, full screen on black. Ends on completion, on any error (no codec, bad file) or on any key. */
    static final class IntroView extends android.widget.FrameLayout {
        static final int FADE_MS = 800;
        private final android.widget.VideoView video;
        private Runnable done;

        IntroView(Context ctx) {
            super(ctx);
            setBackgroundColor(0xFF000000);
            setFocusable(true);
            setFocusableInTouchMode(true);
            video = new android.widget.VideoView(ctx);
            addView(video, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT, android.view.Gravity.CENTER));
        }

        /** nearEnd runs a moment before the last frame, so the caller can fade the next picture in over the video. */
        void play(File file, Runnable nearEnd, Runnable onDone) {
            done = onDone;
            video.setOnPreparedListener(m -> {
                postDelayed(() -> {
                    if (done != null) nearEnd.run();
                }, Math.max(0, m.getDuration() - FADE_MS));
                // Whatever interrupts the video (Home pressed, another window), it must still end.
                postDelayed(this::finish, m.getDuration() + 2000L);
            });
            video.setOnCompletionListener(m -> finish());
            video.setOnErrorListener((m, what, extra) -> { finish(); return true; });
            video.setVideoPath(file.getAbsolutePath());
            requestFocus();
            video.start();
        }

        /** Ends the intro now, as when a key is pressed. */
        void skip() {
            video.stopPlayback();
            finish();
        }

        private void finish() {
            Runnable d = done;
            done = null;
            if (d != null) d.run();
        }

        @Override
        public boolean onKeyDown(int keyCode, android.view.KeyEvent event) {
            video.stopPlayback();
            finish();
            return true;
        }
    }

    /** The background video: muted, looping, behind the wallpaper until its first frame, then the wallpaper steps aside. */
    static final class BackgroundVideo extends android.widget.VideoView {
        BackgroundVideo(Context ctx, File file, Runnable firstFrame) {
            super(ctx);
            setFocusable(false);
            setOnPreparedListener(mp -> {
                mp.setVolume(0f, 0f);
                mp.setLooping(true);
                mp.setOnInfoListener((m, what, extra) -> {
                    if (what == android.media.MediaPlayer.MEDIA_INFO_VIDEO_RENDERING_START) firstFrame.run();
                    return false;
                });
            });
            // A file the TV cannot play leaves the photo on screen.
            setOnErrorListener((m, what, extra) -> true);
            setVideoPath(file.getAbsolutePath());
        }
    }

    static final class SharinganView extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path tomoe = new Path();
        private float t;

        SharinganView(Context ctx) {
            super(ctx);
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        }

        void play(Runnable done) {
            ValueAnimator a = ValueAnimator.ofFloat(0f, 1f).setDuration(2000);
            a.addUpdateListener(v -> {
                t = (float) v.getAnimatedValue();
                invalidate();
            });
            a.addListener(new android.animation.AnimatorListenerAdapter() {
                @Override public void onAnimationEnd(android.animation.Animator animation) {
                    done.run();
                }
            });
            a.start();
        }

        @Override
        protected void onDraw(Canvas canvas) {
            float w = getWidth(), h = getHeight(), cx = w / 2f, cy = h / 2f;
            // Fade in over the first tenth, hold, fade out over the last fifth.
            float alpha = t < 0.1f ? t / 0.1f : t > 0.8f ? (1f - t) / 0.2f : 1f;
            canvas.drawColor(Math.round(200 * alpha) << 24);
            // Grow with a small overshoot in the first 35%, then settle.
            float g = Math.min(1f, t / 0.35f);
            float grow = 0.25f + 0.75f * (1f - (1f - g) * (1f - g)) + (float) Math.sin(g * Math.PI) * 0.08f;
            float r = h * 0.2f * grow;
            // Spin: fast at first, slowing to a stop: two and a half turns in all.
            float spin = 900f * (1f - (1f - t) * (1f - t) * (1f - t));
            int a8 = Math.round(255 * alpha);

            paint.setStyle(Paint.Style.FILL);
            paint.setShader(new RadialGradient(cx, cy, r * 1.7f, Color.argb(Math.round(110 * alpha), 255, 30, 30),
                    Color.argb(0, 255, 0, 0), Shader.TileMode.CLAMP));
            canvas.drawCircle(cx, cy, r * 1.7f, paint);
            paint.setShader(new RadialGradient(cx, cy, r, Color.argb(a8, 255, 92, 92),
                    Color.argb(a8, 190, 8, 16), Shader.TileMode.CLAMP));
            canvas.drawCircle(cx, cy, r, paint);
            paint.setShader(null);

            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(r * 0.07f);
            paint.setColor(Color.argb(a8, 24, 0, 0));
            canvas.drawCircle(cx, cy, r, paint);
            paint.setStrokeWidth(r * 0.025f);
            paint.setColor(Color.argb(Math.round(170 * alpha), 70, 0, 0));
            canvas.drawCircle(cx, cy, r * 0.58f, paint);

            paint.setStyle(Paint.Style.FILL);
            paint.setColor(Color.argb(a8, 12, 0, 0));
            canvas.drawCircle(cx, cy, r * 0.19f, paint);
            canvas.save();
            canvas.rotate(spin, cx, cy);
            for (int k = 0; k < 3; k++) {
                canvas.rotate(120f, cx, cy);
                drawTomoe(canvas, cx + r * 0.58f, cy, r);
            }
            canvas.restore();
        }

        /** A comma: a round head on the ring with a tail curling back along it. */
        private void drawTomoe(Canvas canvas, float hx, float hy, float r) {
            float head = r * 0.13f;
            canvas.drawCircle(hx, hy, head, paint);
            tomoe.reset();
            tomoe.moveTo(hx + head, hy);
            tomoe.quadTo(hx + head * 0.9f, hy + head * 2.6f, hx - head * 1.6f, hy + head * 3.4f);
            tomoe.quadTo(hx - head * 0.2f, hy + head * 1.8f, hx - head, hy);
            tomoe.close();
            canvas.drawPath(tomoe, paint);
        }
    }
}
