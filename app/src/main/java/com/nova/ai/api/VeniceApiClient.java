package com.nova.ai.api;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.nova.ai.utils.LocalStorageManager;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;
import okhttp3.ResponseBody;

public class VeniceApiClient {
    private static final String CHAT_URL = "https://api.venice.ai/api/v1/chat/completions";
    private static final MediaType JSON = MediaType.get("application/json; charset=utf-8");
    private static final int MAX_RETRIES = 3;

    private final OkHttpClient client;
    private final Gson gson;
    private final LocalStorageManager storageManager;
    private final Handler mainHandler;
    private final ExecutorService executor;

    public interface StreamCallback {
        void onStreamChunk(String chunk);
        void onStreamComplete(String fullResponse);
        void onError(String error, int httpCode);
        void onRateLimited(long resetTimestamp, String type);
    }

    public interface SimpleCallback {
        void onSuccess(String response);
        void onError(String error, int httpCode);
    }

    public VeniceApiClient(Context context) {
        this.client = new OkHttpClient.Builder()
                .connectTimeout(30, java.util.concurrent.TimeUnit.SECONDS)
                .readTimeout(120, java.util.concurrent.TimeUnit.SECONDS)
                .build();
        this.gson = new Gson();
        this.storageManager = new LocalStorageManager(context);
        this.mainHandler = new Handler(Looper.getMainLooper());
        this.executor = Executors.newCachedThreadPool();
    }

    public void streamChat(List<Map<String, String>> messages, double temperature,
                           double topP, int topK, double presencePenalty,
                           double frequencyPenalty, int maxTokens, StreamCallback callback) {
        executor.execute(() -> doStreamChat(messages, temperature, topP, topK,
                presencePenalty, frequencyPenalty, maxTokens, callback, 0));
    }

    private void doStreamChat(List<Map<String, String>> messages, double temperature,
                               double topP, int topK, double presencePenalty,
                               double frequencyPenalty, int maxTokens,
                               StreamCallback callback, int retryCount) {
        String apiKey = storageManager.getVeniceApiKey();
        if (apiKey == null || apiKey.isEmpty()) {
            mainHandler.post(() -> callback.onError("No API key configured", 0));
            return;
        }

        JsonObject body = buildChatRequest(messages, temperature, topP, topK,
                presencePenalty, frequencyPenalty, maxTokens, true);

        Request request = new Request.Builder()
                .url(CHAT_URL)
                .header("Authorization", "Bearer " + apiKey)
                .header("Content-Type", "application/json")
                .post(RequestBody.create(gson.toJson(body), JSON))
                .build();

        try (Response response = client.newCall(request).execute()) {
            checkRateLimitHeaders(response, callback);

            if (response.code() == 429) {
                long resetTs = parseResetTimestamp(response);
                String rlType = response.header("x-ratelimit-type", "global");
                mainHandler.post(() -> callback.onRateLimited(resetTs, rlType));
                if (retryCount < MAX_RETRIES) {
                    long delay = (long) Math.pow(2, retryCount) * 1000L;
                    try { Thread.sleep(delay); } catch (InterruptedException ignored) {}
                    doStreamChat(messages, temperature, topP, topK, presencePenalty,
                            frequencyPenalty, maxTokens, callback, retryCount + 1);
                } else {
                    mainHandler.post(() -> callback.onError("Rate limit exceeded after retries", 429));
                }
                return;
            }

            if (response.code() == 402) {
                mainHandler.post(() -> callback.onError("Insufficient balance", 402));
                return;
            }

            if (!response.isSuccessful()) {
                int code = response.code();
                mainHandler.post(() -> callback.onError("HTTP error: " + code, code));
                return;
            }

            ResponseBody responseBody = response.body();
            if (responseBody == null) {
                mainHandler.post(() -> callback.onError("Empty response body", 0));
                return;
            }

            StringBuilder fullResponse = new StringBuilder();
            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(responseBody.byteStream()))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    if (line.startsWith("data: ")) {
                        String data = line.substring(6).trim();
                        if ("[DONE]".equals(data)) break;
                        try {
                            JsonObject json = JsonParser.parseString(data).getAsJsonObject();
                            JsonArray choices = json.getAsJsonArray("choices");
                            if (choices != null && choices.size() > 0) {
                                JsonObject delta = choices.get(0).getAsJsonObject()
                                        .getAsJsonObject("delta");
                                if (delta != null && delta.has("content")
                                        && !delta.get("content").isJsonNull()) {
                                    String chunk = delta.get("content").getAsString();
                                    fullResponse.append(chunk);
                                    final String chunkFinal = chunk;
                                    mainHandler.post(() -> callback.onStreamChunk(chunkFinal));
                                }
                            }
                        } catch (Exception ignored) {}
                    }
                }
            }
            final String full = fullResponse.toString();
            mainHandler.post(() -> callback.onStreamComplete(full));

        } catch (IOException e) {
            if (retryCount < MAX_RETRIES) {
                long delay = (long) Math.pow(2, retryCount) * 1000L;
                try { Thread.sleep(delay); } catch (InterruptedException ignored) {}
                doStreamChat(messages, temperature, topP, topK, presencePenalty,
                        frequencyPenalty, maxTokens, callback, retryCount + 1);
            } else {
                mainHandler.post(() -> callback.onError(e.getMessage(), 0));
            }
        }
    }

    public void nonStreamingChat(List<Map<String, String>> messages, double temperature,
                                  int maxTokens, SimpleCallback callback) {
        executor.execute(() -> {
            String apiKey = storageManager.getVeniceApiKey();
            if (apiKey == null || apiKey.isEmpty()) {
                mainHandler.post(() -> callback.onError("No API key configured", 0));
                return;
            }

            JsonObject body = buildChatRequest(messages, temperature, 0.9, 40,
                    0.0, 0.0, maxTokens, false);

            Request request = new Request.Builder()
                    .url(CHAT_URL)
                    .header("Authorization", "Bearer " + apiKey)
                    .header("Content-Type", "application/json")
                    .post(RequestBody.create(gson.toJson(body), JSON))
                    .build();

            try (Response response = client.newCall(request).execute()) {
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
                JsonArray choices = json.getAsJsonArray("choices");
                if (choices != null && choices.size() > 0) {
                    String content = choices.get(0).getAsJsonObject()
                            .getAsJsonObject("message")
                            .get("content").getAsString();
                    mainHandler.post(() -> callback.onSuccess(content));
                } else {
                    mainHandler.post(() -> callback.onError("No content in response", 0));
                }
            } catch (IOException e) {
                mainHandler.post(() -> callback.onError(e.getMessage(), 0));
            }
        });
    }

    private JsonObject buildChatRequest(List<Map<String, String>> messages,
                                         double temperature, double topP, int topK,
                                         double presencePenalty, double frequencyPenalty,
                                         int maxTokens, boolean stream) {
        JsonArray messagesArray = new JsonArray();
        for (Map<String, String> msg : messages) {
            JsonObject m = new JsonObject();
            m.addProperty("role", msg.get("role"));
            m.addProperty("content", msg.get("content"));
            messagesArray.add(m);
        }

        JsonObject veniceParams = new JsonObject();
        veniceParams.addProperty("enable_e2ee", true);
        veniceParams.addProperty("include_venice_system_prompt", false);
        veniceParams.addProperty("enable_web_search", "off");
        veniceParams.addProperty("enable_web_citations", false);

        JsonObject body = new JsonObject();
        body.addProperty("model", "venice-uncensored");
        body.add("messages", messagesArray);
        body.addProperty("temperature", temperature);
        body.addProperty("top_p", topP);
        body.addProperty("top_k", topK);
        body.addProperty("presence_penalty", presencePenalty);
        body.addProperty("frequency_penalty", frequencyPenalty);
        body.addProperty("max_tokens", maxTokens);
        body.addProperty("stream", stream);
        body.addProperty("n", 1);
        body.add("venice_parameters", veniceParams);
        return body;
    }

    private void checkRateLimitHeaders(Response response, StreamCallback callback) {
        String remaining = response.header("x-ratelimit-remaining-requests");
        if (remaining != null) {
            try {
                int rem = Integer.parseInt(remaining);
                // Low token warning threshold check is handled by the ViewModel
            } catch (NumberFormatException ignored) {}
        }
    }

    private long parseResetTimestamp(Response response) {
        String resetHeader = response.header("x-ratelimit-reset-requests");
        if (resetHeader != null) {
            try {
                return Long.parseLong(resetHeader);
            } catch (NumberFormatException ignored) {}
        }
        return System.currentTimeMillis() / 1000 + 60;
    }

    public int getRemainingRequests(Response response) {
        String header = response.header("x-ratelimit-remaining-requests");
        if (header != null) {
            try { return Integer.parseInt(header); } catch (NumberFormatException ignored) {}
        }
        return -1;
    }

    public int getRemainingTokens(Response response) {
        String header = response.header("x-ratelimit-remaining-tokens");
        if (header != null) {
            try { return Integer.parseInt(header); } catch (NumberFormatException ignored) {}
        }
        return -1;
    }
}
