package com.nova.ai.api;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Handler;
import android.os.Looper;
import android.util.Base64;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.nova.ai.utils.LocalStorageManager;

import java.io.IOException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;
import okhttp3.ResponseBody;

public class PollinationsApiClient {
    private static final String IMAGE_URL = "https://gen.pollinations.ai/v1/images/generations";
    private static final MediaType JSON = MediaType.get("application/json; charset=utf-8");

    private final OkHttpClient client;
    private final Gson gson;
    private final LocalStorageManager storageManager;
    private final Handler mainHandler;
    private final ExecutorService executor;

    public interface ImageCallback {
        void onSuccess(Bitmap bitmap);
        void onError(String error, int httpCode);
    }

    public PollinationsApiClient(Context context) {
        this.client = new OkHttpClient.Builder()
                .connectTimeout(30, java.util.concurrent.TimeUnit.SECONDS)
                .readTimeout(120, java.util.concurrent.TimeUnit.SECONDS)
                .build();
        this.gson = new Gson();
        this.storageManager = new LocalStorageManager(context);
        this.mainHandler = new Handler(Looper.getMainLooper());
        this.executor = Executors.newCachedThreadPool();
    }

    public void generateImage(String prompt, String model, String size, int seed,
                               boolean enhance, ImageCallback callback) {
        executor.execute(() -> {
            String apiKey = storageManager.getPollinationsApiKey();
            if (apiKey == null || apiKey.isEmpty()) {
                mainHandler.post(() -> callback.onError("No Pollinations API key configured", 0));
                return;
            }

            JsonObject body = new JsonObject();
            body.addProperty("prompt", prompt);
            body.addProperty("model", model);
            body.addProperty("size", size);
            body.addProperty("response_format", "b64_json");
            body.addProperty("seed", seed);
            body.addProperty("enhance", enhance);

            Request request = new Request.Builder()
                    .url(IMAGE_URL)
                    .header("Authorization", "Bearer " + apiKey)
                    .header("Content-Type", "application/json")
                    .post(RequestBody.create(gson.toJson(body), JSON))
                    .build();

            try (Response response = client.newCall(request).execute()) {
                if (response.code() == 402) {
                    mainHandler.post(() -> callback.onError("Insufficient balance", 402));
                    return;
                }
                if (!response.isSuccessful()) {
                    int code = response.code();
                    mainHandler.post(() -> callback.onError("HTTP error: " + code, code));
                    return;
                }
                ResponseBody rb = response.body();
                if (rb == null) {
                    mainHandler.post(() -> callback.onError("Empty response", 0));
                    return;
                }
                String bodyStr = rb.string();
                JsonObject json = JsonParser.parseString(bodyStr).getAsJsonObject();
                JsonArray data = json.getAsJsonArray("data");
                if (data != null && data.size() > 0) {
                    String b64 = data.get(0).getAsJsonObject().get("b64_json").getAsString();
                    byte[] imageBytes = Base64.decode(b64, Base64.DEFAULT);
                    Bitmap bitmap = BitmapFactory.decodeByteArray(imageBytes, 0, imageBytes.length);
                    if (bitmap != null) {
                        mainHandler.post(() -> callback.onSuccess(bitmap));
                    } else {
                        mainHandler.post(() -> callback.onError("Failed to decode image", 0));
                    }
                } else {
                    mainHandler.post(() -> callback.onError("No image data in response", 0));
                }
            } catch (IOException e) {
                mainHandler.post(() -> callback.onError(e.getMessage(), 0));
            }
        });
    }
}
