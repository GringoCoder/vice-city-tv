package com.gringocoder.vicecity;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The theme, read from config.json in the app's folder on the TV (Android/data/&lt;package&gt;/files).
 * Everything has a default, so a TV with no theme pushed yet still shows a plain Home.
 */
final class Config {
    private static Config cached;
    private static long cachedStamp = -1;

    final File dir;
    private final JSONObject json;

    private Config(File dir, JSONObject json) {
        this.dir = dir;
        this.json = json;
    }

    /** Re-reads the file only when it changed, so a key press can ask for it. */
    static synchronized Config load(Context context) {
        File dir = context.getExternalFilesDir(null);
        if (dir == null) dir = context.getFilesDir();
        File file = new File(dir, "config.json");
        long stamp = file.lastModified();
        if (cached != null && cached.dir.equals(dir) && stamp == cachedStamp) return cached;
        JSONObject parsed = new JSONObject();
        try {
            parsed = new JSONObject(new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8));
        } catch (IOException | JSONException e) {
            // no theme yet, or a broken one: defaults
        }
        cached = new Config(dir, parsed);
        cachedStamp = stamp;
        return cached;
    }

    String text(String key, String fallback) {
        return json.optString(key, fallback).trim();
    }

    int number(String key, int fallback) {
        return json.optInt(key, fallback);
    }

    boolean flag(String key, boolean fallback) {
        return json.optBoolean(key, fallback);
    }

    /** Package names of the apps on Home's row, in order. */
    List<String> apps() {
        List<String> out = new ArrayList<>();
        JSONArray array = json.optJSONArray("apps");
        if (array != null) {
            for (int i = 0; i < array.length(); i++) {
                String pkg = array.optString(i, "").trim();
                if (!pkg.isEmpty()) out.add(pkg);
            }
        }
        return out;
    }

    /** Remote keycode to the package it launches ("app_keys": {"4062": "com.netflix.ninja"}). */
    Map<Integer, String> appKeys() {
        Map<Integer, String> out = new LinkedHashMap<>();
        JSONObject object = json.optJSONObject("app_keys");
        if (object == null) return out;
        for (Iterator<String> it = object.keys(); it.hasNext(); ) {
            String key = it.next();
            try {
                out.put(Integer.parseInt(key.trim()), object.optString(key, "").trim());
            } catch (NumberFormatException e) {
                // not a keycode: ignored
            }
        }
        return out;
    }

    /** A file in the theme folder by plain name, or null for an empty or path-like name. */
    File file(String name) {
        if (name == null || name.isEmpty() || name.contains("/") || name.contains("\\") || name.contains("..")) return null;
        return new File(dir, name);
    }

    File wallpapers() {
        return new File(dir, "wallpapers");
    }
}
