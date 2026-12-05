package com.gringocoder.vicecity;

import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;

import java.util.HashMap;
import java.util.Map;

/**
 * App icons as plain white marks, all the same visual size. A few apps have a proper white brand mark;
 * any other icon is whitened by dropping its background colour.
 */
final class Logos {
    private static final Map<String, Integer> BRAND = new HashMap<>();

    static {
        BRAND.put("com.google.android.youtube.tv", R.drawable.logo_youtube);
        BRAND.put("com.netflix.ninja", R.drawable.logo_netflix);
        BRAND.put("com.amazon.amazonvideo.livingroom", R.drawable.logo_primevideo);
        BRAND.put("com.spotify.tv.android", R.drawable.logo_spotify);
        BRAND.put("com.android.vending", R.drawable.logo_googleplay);
    }

    private static final int SIZE = 256;   // sharp at the tile size, with room for the focus zoom

    private Logos() {}

    /** The white, evenly sized mark for an installed app, or null if it has no launcher entry. */
    static Drawable load(Context context, String pkg) {
        Integer brand = BRAND.get(pkg);
        Drawable mark;
        if (brand != null) {
            mark = context.getDrawable(brand);
        } else {
            Drawable icon = appIcon(context.getPackageManager(), pkg);
            mark = icon == null ? null : new BitmapDrawable(context.getResources(), whiten(icon));
        }
        return mark == null ? null : evenSize(context, mark);
    }

    static Intent launchIntent(PackageManager pm, String pkg) {
        Intent intent = pm.getLeanbackLaunchIntentForPackage(pkg);
        return intent != null ? intent : pm.getLaunchIntentForPackage(pkg);
    }

    private static Drawable appIcon(PackageManager pm, String pkg) {
        Intent intent = launchIntent(pm, pkg);
        if (intent == null) return null;
        ResolveInfo info = pm.resolveActivity(intent, 0);
        return info == null ? null : info.loadIcon(pm);
    }

    /**
     * White where the icon differs from its background; the whole shape if nothing stands out. Three cases:
     * a transparent background (keep what is painted), a flat colour (keep what differs from the corner),
     * and a gradient (keep only the near-white parts, since there is no one colour to remove). An icon whose
     * "flat" test would keep almost everything has a gradient the corner test missed, so it is redone as one.
     */
    private static Bitmap whiten(Drawable icon) {
        Bitmap src = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888);
        icon.setBounds(0, 0, SIZE, SIZE);
        icon.draw(new Canvas(src));
        int[] px = new int[SIZE * SIZE];
        src.getPixels(px, 0, SIZE, 0, 0, SIZE, SIZE);
        // The corner can be transparent only because an adaptive icon is cut to a rounded shape: then the
        // middle of the left edge is the background colour.
        int corner = (px[0] >>> 24) >= 128 ? px[0] : px[(SIZE / 2) * SIZE + 6];
        boolean transparentBackground = (corner >>> 24) < 128;
        int opaque = 0;
        for (int p : px) if ((p >>> 24) >= 64) opaque++;

        int[] out;
        int kept;
        if (transparentBackground) {
            out = mask(px, corner, MODE_PAINTED);
            kept = count(out);
        } else {
            int mode = borderSpread(px, corner) > 45 ? MODE_GRADIENT : MODE_FLAT;
            out = mask(px, corner, mode);
            kept = count(out);
            if (mode == MODE_FLAT && kept > opaque * 0.8) {
                out = mask(px, corner, MODE_GRADIENT);
                kept = count(out);
            }
            if (kept < opaque / 30) {   // nothing stood out: use the whole shape
                for (int k = 0; k < px.length; k++) out[k] = (px[k] & 0xFF000000) | 0xFFFFFF;
            }
        }
        return Bitmap.createBitmap(out, SIZE, SIZE, Bitmap.Config.ARGB_8888);
    }

    private static final int MODE_PAINTED = 0, MODE_FLAT = 1, MODE_GRADIENT = 2;

    private static int[] mask(int[] px, int corner, int mode) {
        int[] out = new int[px.length];
        for (int i = 0; i < px.length; i++) {
            int a = px[i] >>> 24;
            if (a < 64) continue;
            int alpha;
            if (mode == MODE_PAINTED) {
                alpha = a;
            } else if (mode == MODE_GRADIENT) {
                int lowest = Math.min(Math.min((px[i] >> 16) & 0xFF, (px[i] >> 8) & 0xFF), px[i] & 0xFF);
                alpha = Math.max(0, Math.min(255, (lowest - 150) * 4));
            } else {
                alpha = Math.max(0, Math.min(255, (distance(px[i], corner) - 40) * 4));
            }
            out[i] = (alpha * a / 255) << 24 | 0xFFFFFF;
        }
        return out;
    }

    private static int count(int[] argb) {
        int n = 0;
        for (int p : argb) if ((p >>> 24) > 0) n++;
        return n;
    }

    /** How far, on average, the opaque pixels along the icon's edge are from its corner colour. */
    private static int borderSpread(int[] px, int corner) {
        int ring = SIZE / 12;
        long sum = 0;
        int count = 0;
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                if (x >= ring && x < SIZE - ring && y >= ring && y < SIZE - ring) continue;
                int p = px[y * SIZE + x];
                if ((p >>> 24) < 200) continue;
                sum += distance(p, corner);
                count++;
            }
        }
        return count == 0 ? 0 : (int) (sum / count);
    }

    private static int distance(int a, int b) {
        int dr = ((a >> 16) & 0xFF) - ((b >> 16) & 0xFF);
        int dg = ((a >> 8) & 0xFF) - ((b >> 8) & 0xFF);
        int db = (a & 0xFF) - (b & 0xFF);
        return (int) Math.sqrt(dr * dr + dg * dg + db * db);
    }

    /**
     * Crops to the painted pixels and scales so the average of width and height is the same for every
     * mark (a wide wordmark is not dwarfed by a square one), never wider or taller than the tile.
     */
    private static Drawable evenSize(Context context, Drawable mark) {
        int iw = Math.max(1, mark.getIntrinsicWidth());
        int ih = Math.max(1, mark.getIntrinsicHeight());
        float fit = Math.min((float) SIZE / iw, (float) SIZE / ih);
        int w = Math.max(1, Math.round(iw * fit));
        int h = Math.max(1, Math.round(ih * fit));
        Bitmap drawn = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        mark.setBounds(0, 0, w, h);
        mark.draw(new Canvas(drawn));
        int[] px = new int[w * h];
        drawn.getPixels(px, 0, w, 0, 0, w, h);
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
        if (x1 < x0) return mark;
        int cw = x1 - x0 + 1, ch = y1 - y0 + 1;
        float scale = Math.min(0.66f * SIZE / ((cw + ch) / 2f), 0.96f * SIZE / Math.max(cw, ch));
        int ow = Math.max(1, Math.round(cw * scale)), oh = Math.max(1, Math.round(ch * scale));
        Bitmap out = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888);
        int left = (SIZE - ow) / 2, top = (SIZE - oh) / 2;
        new Canvas(out).drawBitmap(drawn, new Rect(x0, y0, x1 + 1, y1 + 1),
                new Rect(left, top, left + ow, top + oh), new Paint(Paint.FILTER_BITMAP_FLAG));
        return new BitmapDrawable(context.getResources(), out);
    }
}
