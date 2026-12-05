package com.gringocoder.vicecity;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.database.Cursor;
import android.net.Uri;
import android.os.ParcelFileDescriptor;

import java.io.File;
import java.io.FileNotFoundException;
import java.util.List;
import java.util.regex.Pattern;

/**
 * A way to put theme files into the app's folder when the adb shell cannot write to Android/data:
 * {@code content write --uri content://com.gringocoder.vicecity.theme/wallpapers/a.jpg < a.jpg}.
 * The manifest limits it to callers holding WRITE_SECURE_SETTINGS (the adb shell). Paths are one or two
 * plain names deep, so nothing can reach outside the folder.
 */
public final class ThemeProvider extends ContentProvider {
    private static final Pattern NAME = Pattern.compile("[A-Za-z0-9][A-Za-z0-9._-]{0,127}");

    @Override
    public boolean onCreate() {
        return true;
    }

    private File target(Uri uri) throws FileNotFoundException {
        List<String> parts = uri.getPathSegments();
        if (parts.isEmpty() || parts.size() > 2) throw new FileNotFoundException("path");
        for (String part : parts) {
            if (!NAME.matcher(part).matches() || part.contains("..")) throw new FileNotFoundException("name");
        }
        File root = getContext().getExternalFilesDir(null);
        if (root == null) root = getContext().getFilesDir();
        File file = parts.size() == 1 ? new File(root, parts.get(0)) : new File(new File(root, parts.get(0)), parts.get(1));
        File parent = file.getParentFile();
        if (parent != null && !parent.isDirectory() && !parent.mkdirs()) throw new FileNotFoundException("folder");
        return file;
    }

    @Override
    public ParcelFileDescriptor openFile(Uri uri, String mode) throws FileNotFoundException {
        File file = target(uri);
        int flags = mode.contains("w")
                ? ParcelFileDescriptor.MODE_WRITE_ONLY | ParcelFileDescriptor.MODE_CREATE | ParcelFileDescriptor.MODE_TRUNCATE
                : ParcelFileDescriptor.MODE_READ_ONLY;
        return ParcelFileDescriptor.open(file, flags);
    }

    @Override
    public int delete(Uri uri, String selection, String[] selectionArgs) {
        try {
            File file = target(uri);
            File[] children = file.listFiles();
            if (children != null) {
                int n = 0;
                for (File child : children) if (child.isFile() && child.delete()) n++;
                return n;
            }
            return file.delete() ? 1 : 0;
        } catch (FileNotFoundException e) {
            return 0;
        }
    }

    @Override
    public Cursor query(Uri uri, String[] projection, String selection, String[] selectionArgs, String sortOrder) {
        return null;
    }

    @Override
    public String getType(Uri uri) {
        return null;
    }

    @Override
    public Uri insert(Uri uri, ContentValues values) {
        return null;
    }

    @Override
    public int update(Uri uri, ContentValues values, String selection, String[] selectionArgs) {
        return 0;
    }
}
