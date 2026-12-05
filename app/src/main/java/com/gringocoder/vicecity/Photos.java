package com.gringocoder.vicecity;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Random;

/** The wallpaper pack: finding the pictures and decoding one to the size of the screen. */
final class Photos {
    private static final Random RANDOM = new Random();

    private Photos() {}

    /** Every jpg and png in the folder, by name. */
    static List<File> list(File folder) {
        List<File> out = new ArrayList<>();
        File[] files = folder.listFiles();
        if (files == null) return out;
        Arrays.sort(files);
        for (File f : files) {
            String name = f.getName().toLowerCase(Locale.ROOT);
            if (f.isFile() && !name.startsWith(".") && (name.endsWith(".jpg") || name.endsWith(".jpeg") || name.endsWith(".png"))) {
                out.add(f);
            }
        }
        return out;
    }

    /** A random picture that is not {@code avoid}, unless it is the only one. */
    static File pick(List<File> all, File avoid) {
        if (all.isEmpty()) return null;
        List<File> candidates = new ArrayList<>(all);
        if (candidates.size() > 1) candidates.remove(avoid);
        return candidates.get(RANDOM.nextInt(candidates.size()));
    }

    /**
     * The picture scaled down (by powers of two, which is cheap) until it is just big enough to cover
     * width x height, then darkened by dimPercent. Null if the file cannot be read.
     */
    static Bitmap decode(File file, int width, int height, int dimPercent) {
        try {
            BitmapFactory.Options bounds = new BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(file.getPath(), bounds);
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null;
            int sample = 1;
            while (bounds.outWidth / (sample * 2) >= width && bounds.outHeight / (sample * 2) >= height) sample *= 2;
            BitmapFactory.Options options = new BitmapFactory.Options();
            options.inSampleSize = sample;
            options.inMutable = true;
            Bitmap bitmap = BitmapFactory.decodeFile(file.getPath(), options);
            if (bitmap != null && dimPercent > 0) {
                new Canvas(bitmap).drawColor((Math.min(dimPercent, 90) * 255 / 100) << 24);
            }
            return bitmap;
        } catch (RuntimeException | OutOfMemoryError e) {
            return null;
        }
    }
}
