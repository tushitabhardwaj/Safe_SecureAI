package com.tushita.safe_secureai;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;

import androidx.annotation.NonNull;

import com.google.common.util.concurrent.FutureCallback;
import com.google.common.util.concurrent.Futures;
import com.google.common.util.concurrent.ListenableFuture;
import com.google.firebase.ai.FirebaseAI;
import com.google.firebase.ai.GenerativeModel;
import com.google.firebase.ai.java.ChatFutures;
import com.google.firebase.ai.java.GenerativeModelFutures;
import com.google.firebase.ai.type.Content;
import com.google.firebase.ai.type.GenerateContentResponse;
import com.google.firebase.ai.type.GenerationConfig;
import com.google.firebase.ai.type.GenerativeBackend;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;

/**
 * Shared Firebase AI Logic (Gemini) helper for Safe Secure AI.
 * Uses Gemini 2.5 Flash via GenerativeBackend.googleAI() with zero custom training.
 */
public class SafeAiClient {

    private static final String MODEL_NAME = "gemini-2.5-flash";
    private static final Executor BACKGROUND_EXECUTOR = Executors.newCachedThreadPool();
    private static final Handler MAIN_HANDLER = new Handler(Looper.getMainLooper());

    public interface TextCallback {
        void onSuccess(String text);
        void onError(String errorMessage);
    }

    public interface LinesCallback {
        void onSuccess(List<String> lines);
        void onFallback(List<String> fallbackLines);
    }

    public interface AreaRiskCallback {
        void onSuccess(AreaRiskAssessment assessment);
        void onError(String errorMessage);
    }

    public static class CrowdSignal {
        public final String condition;
        public final int riskScore;
        public final double distanceKm;
        public final long ageMinutes;

        public CrowdSignal(String condition, int riskScore, double distanceKm, long ageMinutes) {
            this.condition = condition;
            this.riskScore = riskScore;
            this.distanceKm = distanceKm;
            this.ageMinutes = ageMinutes;
        }
    }

    public static class IncidentSignal {
        public final String category;
        public final String description;
        public final String status;
        public final double distanceKm;
        public final long ageMinutes;

        public IncidentSignal(
                String category,
                String description,
                String status,
                double distanceKm,
                long ageMinutes
        ) {
            this.category = category;
            this.description = description;
            this.status = status;
            this.distanceKm = distanceKm;
            this.ageMinutes = ageMinutes;
        }
    }

    public static class AreaRiskAssessment {
        public final int riskScore;
        public final String riskLevel;
        public final String summary;
        public final String advice;

        public AreaRiskAssessment(int riskScore, String riskLevel, String summary, String advice) {
            this.riskScore = riskScore;
            this.riskLevel = riskLevel;
            this.summary = summary;
            this.advice = advice;
        }
    }

    private static GenerativeModelFutures createTextModel(int maxOutputTokens, String responseMimeType) {
        GenerationConfig.Builder configBuilder = new GenerationConfig.Builder()
                .setMaxOutputTokens(maxOutputTokens)
                .setTemperature(0.4f);

        if (responseMimeType != null && !responseMimeType.isEmpty()) {
            configBuilder.setResponseMimeType(responseMimeType);
        }

        GenerativeModel rawModel = FirebaseAI.getInstance(GenerativeBackend.googleAI())
                .generativeModel(MODEL_NAME, configBuilder.build());

        return GenerativeModelFutures.from(rawModel);
    }

    public static ChatFutures startSafetyAssistantChat(String userContextSummary) {
        GenerativeModelFutures model = createTextModel(450, null);

        String systemContext =
                "You are Safe Secure AI, a calm, concise personal safety assistant inside an emergency safety Android app. "
                        + "Give practical, actionable, easy-to-scan steps in short bullet points or 2-4 crisp sentences. "
                        + "If the user appears to be in immediate physical danger, remind them right at the top to use SOS or call 112/emergency services. "
                        + "Never invent phone numbers or claim you called authorities yourself. "
                        + (userContextSummary != null && !userContextSummary.isEmpty()
                        ? "Current user context: " + userContextSummary
                        : "");

        Content introUser = new Content.Builder()
                .setRole("user")
                .addText(systemContext)
                .build();

        Content introModel = new Content.Builder()
                .setRole("model")
                .addText("Understood. I will act as Safe Secure AI and provide concise, calm, actionable safety guidance.")
                .build();

        return model.startChat(Arrays.asList(introUser, introModel));
    }

    public static void sendChatMessage(
            @NonNull ChatFutures chat,
            @NonNull String userMessage,
            @NonNull TextCallback callback
    ) {
        try {
            Content messageContent = new Content.Builder()
                    .setRole("user")
                    .addText(userMessage)
                    .build();

            ListenableFuture<GenerateContentResponse> future = chat.sendMessage(messageContent);
            Futures.addCallback(future, new FutureCallback<GenerateContentResponse>() {
                @Override
                public void onSuccess(GenerateContentResponse result) {
                    String text = result != null ? result.getText() : null;
                    MAIN_HANDLER.post(() -> {
                        if (text != null && !text.trim().isEmpty()) {
                            callback.onSuccess(text.trim());
                        } else {
                            callback.onError("Empty AI response");
                        }
                    });
                }

                @Override
                public void onFailure(@NonNull Throwable t) {
                    MAIN_HANDLER.post(() -> callback.onError(
                            t.getMessage() != null ? t.getMessage() : "AI request failed"
                    ));
                }
            }, BACKGROUND_EXECUTOR);
        } catch (Exception e) {
            MAIN_HANDLER.post(() -> callback.onError(
                    e.getMessage() != null ? e.getMessage() : "Firebase AI is not initialized"
            ));
        }
    }

    public static void generateFakeCallLines(
            @NonNull String callerName,
            @NonNull String scenario,
            @NonNull LinesCallback callback
    ) {
        List<String> fallbackLines = getFallbackFakeCallLines(callerName, scenario);

        try {
            GenerativeModelFutures model = createTextModel(300, "application/json");
            String prompt = String.format(
                    Locale.US,
                    "Generate 4 short, realistic, natural spoken phone-call lines for a simulated safety call. "
                            + "Caller persona: %s. Scenario: %s. "
                            + "The caller should sound reassuring, like they are tracking the user's live location and arriving nearby soon, "
                            + "helping deter anyone listening nearby. Keep each line under 18 words. "
                            + "Return ONLY JSON: {\"lines\": [\"line1\", \"line2\", \"line3\", \"line4\"]}",
                    callerName,
                    scenario
            );

            Content content = new Content.Builder().addText(prompt).build();
            ListenableFuture<GenerateContentResponse> future = model.generateContent(content);

            Futures.addCallback(future, new FutureCallback<GenerateContentResponse>() {
                @Override
                public void onSuccess(GenerateContentResponse result) {
                    try {
                        String raw = cleanJson(result != null ? result.getText() : "");
                        JSONObject json = new JSONObject(raw);
                        JSONArray array = json.optJSONArray("lines");
                        List<String> parsed = new ArrayList<>();
                        if (array != null) {
                            for (int i = 0; i < array.length(); i++) {
                                String line = array.optString(i, "").trim();
                                if (!line.isEmpty()) {
                                    parsed.add(line);
                                }
                            }
                        }
                        if (parsed.size() >= 2) {
                            MAIN_HANDLER.post(() -> callback.onSuccess(parsed));
                        } else {
                            MAIN_HANDLER.post(() -> callback.onFallback(fallbackLines));
                        }
                    } catch (Exception e) {
                        MAIN_HANDLER.post(() -> callback.onFallback(fallbackLines));
                    }
                }

                @Override
                public void onFailure(@NonNull Throwable t) {
                    MAIN_HANDLER.post(() -> callback.onFallback(fallbackLines));
                }
            }, BACKGROUND_EXECUTOR);
        } catch (Exception e) {
            MAIN_HANDLER.post(() -> callback.onFallback(fallbackLines));
        }
    }

    public static List<String> getFallbackFakeCallLines(String callerName, String scenario) {
        if (scenario != null && scenario.toLowerCase(Locale.US).contains("cab")) {
            return Arrays.asList(
                    "Hey, I have your live cab tracking open on my screen right now.",
                    "Yes, I can see the route. Stay on the phone with me until you reach.",
                    "I am already waiting outside the main gate with the security guard.",
                    "Just keep talking to me normally, I am watching your location live."
            );
        }
        if (scenario != null && scenario.toLowerCase(Locale.US).contains("late")) {
            return Arrays.asList(
                    "Hello? Good, I'm just two minutes away from your pin now.",
                    "Stay near the well-lit shop entrance, don't walk into the side lane.",
                    "I have your live GPS shared with me and Bhai is on the way too.",
                    "Keep me on speaker until you see my headlights pull up."
            );
        }
        return Arrays.asList(
                "Hello? Hey, can you hear me clearly?",
                "Alright, I'm literally two minutes away from your location right now.",
                "Stay right where there are people and lights. I can see your live location.",
                "Don't hang up, keep talking to me until I reach you."
        );
    }

    public static void analyseAreaRiskWithGemini(
            double latitude,
            double longitude,
            float gpsAccuracyMeters,
            String localTimeInfo,
            @NonNull List<CrowdSignal> crowdSignals,
            @NonNull List<IncidentSignal> incidentSignals,
            @NonNull AreaRiskCallback callback
    ) {
        try {
            GenerativeModelFutures model = createTextModel(320, "application/json");

            StringBuilder promptBuilder = new StringBuilder();
            promptBuilder.append("You are an urban safety and crowd-risk assessment engine. ");
            promptBuilder.append("Predict the current area safety risk (0 to 100) using ONLY the real-time app signals below. ");
            promptBuilder.append("Give higher weight to fresher reports (smaller ageMinutes), closer reports (smaller distanceKm), ");
            promptBuilder.append("severe incident categories (stampede, harassment, fire, accident), and late-night hours.\n\n");
            promptBuilder.append(String.format(
                    Locale.US,
                    "User context: time=%s, lat=%.5f, lon=%.5f, gpsAccuracy=%.0fm\n",
                    localTimeInfo, latitude, longitude, gpsAccuracyMeters
            ));

            promptBuilder.append("Nearby crowdReports (within 2 km, last 60 min): count=")
                    .append(crowdSignals.size()).append("\n");
            for (int i = 0; i < Math.min(crowdSignals.size(), 15); i++) {
                CrowdSignal s = crowdSignals.get(i);
                promptBuilder.append(String.format(
                        Locale.US,
                        "- score=%d/100, condition=\"%s\", dist=%.2fkm, age=%dmin\n",
                        s.riskScore, sanitize(s.condition), s.distanceKm, s.ageMinutes
                ));
            }

            promptBuilder.append("Nearby incidentReports (within 2 km, last 6 hours): count=")
                    .append(incidentSignals.size()).append("\n");
            for (int i = 0; i < Math.min(incidentSignals.size(), 10); i++) {
                IncidentSignal inc = incidentSignals.get(i);
                promptBuilder.append(String.format(
                        Locale.US,
                        "- category=\"%s\", status=\"%s\", dist=%.2fkm, age=%dmin, desc=\"%s\"\n",
                        sanitize(inc.category), sanitize(inc.status), inc.distanceKm, inc.ageMinutes,
                        sanitize(inc.description)
                ));
            }

            promptBuilder.append("\nReturn ONLY valid JSON with exact keys:\n");
            promptBuilder.append("{\"riskScore\": <int 0-100>, \"riskLevel\": \"LOW|MODERATE|HIGH|CRITICAL\", ");
            promptBuilder.append("\"summary\": \"<1 concise sentence explaining the score>\", ");
            promptBuilder.append("\"advice\": \"<1 concise actionable safety tip>\"}");

            Content content = new Content.Builder().addText(promptBuilder.toString()).build();
            ListenableFuture<GenerateContentResponse> future = model.generateContent(content);

            Futures.addCallback(future, new FutureCallback<GenerateContentResponse>() {
                @Override
                public void onSuccess(GenerateContentResponse result) {
                    try {
                        String raw = cleanJson(result != null ? result.getText() : "");
                        JSONObject json = new JSONObject(raw);
                        int score = Math.max(0, Math.min(100, json.optInt("riskScore", 25)));
                        String level = json.optString("riskLevel", deriveLevel(score))
                                .trim().toUpperCase(Locale.US);
                        String summary = json.optString("summary", "AI assessment completed.").trim();
                        String advice = json.optString("advice", "Stay alert and keep Safe Journey ready.").trim();

                        AreaRiskAssessment assessment = new AreaRiskAssessment(score, level, summary, advice);
                        MAIN_HANDLER.post(() -> callback.onSuccess(assessment));
                    } catch (Exception e) {
                        MAIN_HANDLER.post(() -> callback.onError("Unable to parse AI risk response"));
                    }
                }

                @Override
                public void onFailure(@NonNull Throwable t) {
                    MAIN_HANDLER.post(() -> callback.onError(
                            t.getMessage() != null ? t.getMessage() : "Gemini risk analysis failed"
                    ));
                }
            }, BACKGROUND_EXECUTOR);
        } catch (Exception e) {
            MAIN_HANDLER.post(() -> callback.onError(
                    e.getMessage() != null ? e.getMessage() : "Firebase AI is unavailable"
            ));
        }
    }

    private static String deriveLevel(int score) {
        if (score <= 30) return "LOW";
        if (score <= 60) return "MODERATE";
        if (score <= 85) return "HIGH";
        return "CRITICAL";
    }

    private static String cleanJson(String raw) {
        if (raw == null) return "";
        String trimmed = raw.trim();
        if (trimmed.startsWith("```json")) {
            trimmed = trimmed.substring(7);
        } else if (trimmed.startsWith("```")) {
            trimmed = trimmed.substring(3);
        }
        if (trimmed.endsWith("```")) {
            trimmed = trimmed.substring(0, trimmed.length() - 3);
        }
        return trimmed.trim();
    }

    private static String sanitize(String input) {
        if (input == null) return "";
        return input.replace("\"", "'").replace("\n", " ").trim();
    }
}
