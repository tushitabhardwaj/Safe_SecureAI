package com.tushita.safe_secureai;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Handler;
import android.os.Looper;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Lightweight HTTP client for the Safe_SecureAI Python FastAPI Vision Backend.
 * Uses standard HttpURLConnection so no additional external Gradle dependencies are needed.
 */
public final class AiBackendClient {

    private static final String PREFS_NAME = "safe_secureai_ai_prefs";
    private static final String KEY_SERVER_URL = "ai_server_url";
    // 10.0.2.2 routes to host PC localhost from the Android Emulator.
    public static final String DEFAULT_SERVER_URL = "http://10.0.2.2:8000";

    private static final ExecutorService EXECUTOR = Executors.newCachedThreadPool();
    private static final Handler MAIN_HANDLER = new Handler(Looper.getMainLooper());

    private AiBackendClient() {
    }

    public static class AiStatus {
        public boolean running;
        public String source;
        public String engineMode;
        public String cameraId;
        public double latitude;
        public double longitude;
        public int personCount;
        public int riskScore;
        public String crowdLevel;
        public double avgSpeedPxPerSec;
        public boolean movementAnomaly;
        public double fps;
        public int pendingReviewCount;
    }

    public static class AiThreatAlert {
        public String id;
        public String eventType;
        public String title;
        public String description;
        public double confidence;
        public String timestamp;
        public String cameraId;
        public double latitude;
        public double longitude;
        public int personCount;
        public int riskScore;
        public String snapshotUrl;
        public String reviewStatus;
        public boolean needsHumanReview;
    }

    public interface StatusCallback {
        void onSuccess(AiStatus status);
        void onError(String message);
    }

    public interface AlertsCallback {
        void onSuccess(List<AiThreatAlert> alerts);
        void onError(String message);
    }

    public interface BitmapCallback {
        void onSuccess(Bitmap bitmap);
        void onError(String message);
    }

    public interface ActionCallback {
        void onSuccess(String message);
        void onError(String message);
    }

    public static String getServerUrl(Context context) {
        SharedPreferences prefs =
                context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        String saved = prefs.getString(KEY_SERVER_URL, DEFAULT_SERVER_URL);
        if (saved == null || saved.trim().isEmpty()) {
            return DEFAULT_SERVER_URL;
        }
        return normalizeBaseUrl(saved);
    }

    public static void setServerUrl(Context context, String rawUrl) {
        String normalized = normalizeBaseUrl(rawUrl);
        if (normalized.isEmpty()) {
            normalized = DEFAULT_SERVER_URL;
        }
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_SERVER_URL, normalized)
                .apply();
    }

    public static String normalizeBaseUrl(String rawUrl) {
        if (rawUrl == null) {
            return DEFAULT_SERVER_URL;
        }
        String trimmed = rawUrl.trim();
        if (trimmed.isEmpty()) {
            return DEFAULT_SERVER_URL;
        }
        if (!trimmed.startsWith("http://") && !trimmed.startsWith("https://")) {
            trimmed = "http://" + trimmed;
        }
        while (trimmed.endsWith("/")) {
            trimmed = trimmed.substring(0, trimmed.length() - 1);
        }
        return trimmed;
    }

    public static void fetchStatus(Context context, StatusCallback callback) {
        String baseUrl = getServerUrl(context);
        EXECUTOR.execute(() -> {
            try {
                String body = httpGetText(baseUrl + "/api/status");
                JSONObject json = new JSONObject(body);
                AiStatus status = new AiStatus();
                status.running = json.optBoolean("running", false);
                status.source = json.optString("source", "simulation");
                status.engineMode = json.optString("engineMode", "simulation");
                status.cameraId = json.optString("cameraId", "CAM-GATE-01");
                status.latitude = json.optDouble("latitude", 0.0);
                status.longitude = json.optDouble("longitude", 0.0);
                status.personCount = json.optInt("personCount", 0);
                status.riskScore = json.optInt("riskScore", 0);
                status.crowdLevel = json.optString("crowdLevel", "LOW");
                status.avgSpeedPxPerSec = json.optDouble("avgSpeedPxPerSec", 0.0);
                status.movementAnomaly = json.optBoolean("movementAnomaly", false);
                status.fps = json.optDouble("fps", 0.0);
                status.pendingReviewCount = json.optInt("pendingReviewCount", 0);

                MAIN_HANDLER.post(() -> callback.onSuccess(status));
            } catch (Exception error) {
                MAIN_HANDLER.post(() -> callback.onError(formatError(error)));
            }
        });
    }

    public static void fetchAlerts(Context context, AlertsCallback callback) {
        String baseUrl = getServerUrl(context);
        EXECUTOR.execute(() -> {
            try {
                String body = httpGetText(baseUrl + "/api/alerts");
                JSONObject root = new JSONObject(body);
                JSONArray array = root.optJSONArray("alerts");
                List<AiThreatAlert> list = new ArrayList<>();
                if (array != null) {
                    for (int i = 0; i < array.length(); i++) {
                        JSONObject item = array.getJSONObject(i);
                        AiThreatAlert alert = new AiThreatAlert();
                        alert.id = item.optString("id", "");
                        alert.eventType = item.optString("eventType", "UNKNOWN");
                        alert.title = item.optString("title", "AI Threat Event");
                        alert.description = item.optString("description", "");
                        alert.confidence = item.optDouble("confidence", 0.0);
                        alert.timestamp = item.optString("timestamp", "");
                        alert.cameraId = item.optString("cameraId", "CAM-GATE-01");
                        alert.latitude = item.optDouble("latitude", 0.0);
                        alert.longitude = item.optDouble("longitude", 0.0);
                        alert.personCount = item.optInt("personCount", 0);
                        alert.riskScore = item.optInt("riskScore", 0);
                        alert.snapshotUrl = item.isNull("snapshotUrl")
                                ? null
                                : item.optString("snapshotUrl", null);
                        alert.reviewStatus = item.optString("reviewStatus", "pending_review");
                        alert.needsHumanReview = item.optBoolean("needsHumanReview", true);
                        list.add(alert);
                    }
                }
                MAIN_HANDLER.post(() -> callback.onSuccess(list));
            } catch (Exception error) {
                MAIN_HANDLER.post(() -> callback.onError(formatError(error)));
            }
        });
    }

    public static void fetchSnapshot(
            Context context,
            String endpointOrPath,
            BitmapCallback callback
    ) {
        String baseUrl = getServerUrl(context);
        String fullUrl = endpointOrPath.startsWith("http")
                ? endpointOrPath
                : baseUrl + (endpointOrPath.startsWith("/") ? endpointOrPath : "/" + endpointOrPath);

        EXECUTOR.execute(() -> {
            HttpURLConnection conn = null;
            try {
                URL url = new URL(fullUrl);
                conn = (HttpURLConnection) url.openConnection();
                conn.setConnectTimeout(3500);
                conn.setReadTimeout(4500);
                conn.setUseCaches(false);
                int code = conn.getResponseCode();
                if (code < 200 || code >= 300) {
                    throw new IllegalStateException("HTTP " + code);
                }
                try (InputStream is = conn.getInputStream()) {
                    Bitmap bitmap = BitmapFactory.decodeStream(is);
                    if (bitmap == null) {
                        throw new IllegalStateException("Empty image stream");
                    }
                    MAIN_HANDLER.post(() -> callback.onSuccess(bitmap));
                }
            } catch (Exception error) {
                MAIN_HANDLER.post(() -> callback.onError(formatError(error)));
            } finally {
                if (conn != null) {
                    conn.disconnect();
                }
            }
        });
    }

    public static void reviewAlert(
            Context context,
            String alertId,
            String decision,
            ActionCallback callback
    ) {
        String baseUrl = getServerUrl(context);
        EXECUTOR.execute(() -> {
            try {
                JSONObject payload = new JSONObject();
                payload.put("decision", decision);
                payload.put("reviewer_id", "android_admin");
                httpPostJson(baseUrl + "/api/alerts/" + alertId + "/review", payload.toString());
                MAIN_HANDLER.post(() -> callback.onSuccess("Alert marked " + decision));
            } catch (Exception error) {
                MAIN_HANDLER.post(() -> callback.onError(formatError(error)));
            }
        });
    }

    public static void switchSource(
            Context context,
            String source,
            ActionCallback callback
    ) {
        String baseUrl = getServerUrl(context);
        EXECUTOR.execute(() -> {
            try {
                JSONObject payload = new JSONObject();
                payload.put("source", source);
                httpPostJson(baseUrl + "/api/source", payload.toString());
                MAIN_HANDLER.post(() -> callback.onSuccess("Switched source to " + source));
            } catch (Exception error) {
                MAIN_HANDLER.post(() -> callback.onError(formatError(error)));
            }
        });
    }

    private static String httpGetText(String targetUrl) throws Exception {
        HttpURLConnection conn = null;
        try {
            URL url = new URL(targetUrl);
            conn = (HttpURLConnection) url.openConnection();
            conn.setRequestMethod("GET");
            conn.setConnectTimeout(3500);
            conn.setReadTimeout(4500);
            int code = conn.getResponseCode();
            InputStream stream = code >= 200 && code < 300
                    ? conn.getInputStream()
                    : conn.getErrorStream();
            String response = readStream(stream);
            if (code < 200 || code >= 300) {
                throw new IllegalStateException("HTTP " + code + ": " + response);
            }
            return response;
        } finally {
            if (conn != null) {
                conn.disconnect();
            }
        }
    }

    private static String httpPostJson(String targetUrl, String jsonBody) throws Exception {
        HttpURLConnection conn = null;
        try {
            URL url = new URL(targetUrl);
            conn = (HttpURLConnection) url.openConnection();
            conn.setRequestMethod("POST");
            conn.setConnectTimeout(4000);
            conn.setReadTimeout(6000);
            conn.setDoOutput(true);
            conn.setRequestProperty("Content-Type", "application/json; charset=UTF-8");

            byte[] bytes = jsonBody.getBytes(StandardCharsets.UTF_8);
            try (OutputStream os = conn.getOutputStream()) {
                os.write(bytes);
            }

            int code = conn.getResponseCode();
            InputStream stream = code >= 200 && code < 300
                    ? conn.getInputStream()
                    : conn.getErrorStream();
            String response = readStream(stream);
            if (code < 200 || code >= 300) {
                throw new IllegalStateException("HTTP " + code + ": " + response);
            }
            return response;
        } finally {
            if (conn != null) {
                conn.disconnect();
            }
        }
    }

    private static String readStream(InputStream stream) throws Exception {
        if (stream == null) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(stream, StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                sb.append(line);
            }
        }
        return sb.toString();
    }

    private static String formatError(Exception error) {
        String msg = error.getMessage();
        return (msg == null || msg.trim().isEmpty())
                ? error.getClass().getSimpleName()
                : msg;
    }
}
