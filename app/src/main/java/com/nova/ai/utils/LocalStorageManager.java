package com.nova.ai.utils;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import com.nova.ai.data.model.ImageHistoryEntry;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.lang.reflect.Type;
import java.util.ArrayList;
import java.util.List;

public class LocalStorageManager {
    private static final String PREFS_NAME = "nova_ai_prefs";
    private static final String KEY_VENICE_API_KEY = "venice_api_key";
    private static final String KEY_POLLINATIONS_API_KEY = "pollinations_api_key";
    private static final String KEY_IMAGE_HISTORY = "image_history";
    private static final String KEY_THEME_PREF = "theme_pref";
    private static final String KEY_CHAT_DEFAULTS = "chat_defaults";

    private final SharedPreferences prefs;
    private final Context context;
    private final Gson gson;

    public LocalStorageManager(Context context) {
        this.context = context.getApplicationContext();
        this.prefs = this.context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        this.gson = new Gson();
    }

    // API Keys
    public void saveVeniceApiKey(String key) {
        prefs.edit().putString(KEY_VENICE_API_KEY, key).apply();
    }

    public String getVeniceApiKey() {
        return prefs.getString(KEY_VENICE_API_KEY, "");
    }

    public void savePollinationsApiKey(String key) {
        prefs.edit().putString(KEY_POLLINATIONS_API_KEY, key).apply();
    }

    public String getPollinationsApiKey() {
        return prefs.getString(KEY_POLLINATIONS_API_KEY, "");
    }

    // Theme
    public void saveThemePref(int mode) {
        prefs.edit().putInt(KEY_THEME_PREF, mode).apply();
    }

    public int getThemePref() {
        return prefs.getInt(KEY_THEME_PREF, -1); // -1 = follow system
    }

    // Chat defaults
    public void saveChatDefaults(String json) {
        prefs.edit().putString(KEY_CHAT_DEFAULTS, json).apply();
    }

    public String getChatDefaults() {
        return prefs.getString(KEY_CHAT_DEFAULTS, null);
    }

    // Image history
    public List<ImageHistoryEntry> loadImageHistory() {
        String json = prefs.getString(KEY_IMAGE_HISTORY, null);
        if (json == null) return new ArrayList<>();
        Type type = new TypeToken<List<ImageHistoryEntry>>(){}.getType();
        List<ImageHistoryEntry> list = gson.fromJson(json, type);
        return list != null ? list : new ArrayList<>();
    }

    public void saveImageHistory(List<ImageHistoryEntry> history) {
        prefs.edit().putString(KEY_IMAGE_HISTORY, gson.toJson(history)).apply();
    }

    public void addImageHistoryEntry(ImageHistoryEntry entry) {
        List<ImageHistoryEntry> history = loadImageHistory();
        history.add(0, entry);
        saveImageHistory(history);
    }

    public void deleteImageHistoryEntry(ImageHistoryEntry entry) {
        List<ImageHistoryEntry> history = loadImageHistory();
        history.removeIf(e -> e.getTimestamp() == entry.getTimestamp());
        saveImageHistory(history);
        if (entry.getLocalFilePath() != null) {
            File file = new File(entry.getLocalFilePath());
            if (file.exists()) file.delete();
        }
    }

    // File storage: save image bitmap
    public String saveImageToCache(Bitmap bitmap) throws IOException {
        String filename = "img_" + System.currentTimeMillis() + ".png";
        File file = new File(context.getCacheDir(), filename);
        try (FileOutputStream fos = new FileOutputStream(file)) {
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, fos);
        }
        return file.getAbsolutePath();
    }

    // Archived branch
    public void saveArchivedBranch(String branchId, String json) throws IOException {
        String filename = "archived_branch_" + branchId + "_" + System.currentTimeMillis() + ".json";
        File dir = context.getExternalFilesDir(null);
        if (dir == null) throw new IOException("External storage unavailable");
        File file = new File(dir, filename);
        try (java.io.FileWriter fw = new java.io.FileWriter(file)) {
            fw.write(json);
        }
    }

    public String loadArchivedBranch(String filePath) throws IOException {
        File file = new File(filePath);
        StringBuilder sb = new StringBuilder();
        try (java.io.BufferedReader br = new java.io.BufferedReader(new java.io.FileReader(file))) {
            String line;
            while ((line = br.readLine()) != null) sb.append(line).append('\n');
        }
        return sb.toString();
    }

    // Export all data as JSON string
    public String exportAllData(Object dataObject) {
        return gson.toJson(dataObject);
    }
}
