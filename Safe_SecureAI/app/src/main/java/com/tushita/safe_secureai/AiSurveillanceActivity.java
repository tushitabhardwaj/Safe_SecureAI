package com.tushita.safe_secureai;

import android.app.AlertDialog;
import android.graphics.Color;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.GeoPoint;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Admin surveillance console connecting Safe_SecureAI to the Python YOLO + ByteTrack backend.
 * Displays live tracking/heatmap snapshots and routes AI-flagged threat events for human review.
 */
public class AiSurveillanceActivity extends AppCompatActivity {

    private static final long POLL_INTERVAL_MS = 1300L;

    private TextView aiBackButton;
    private TextView aiServerStatusText;
    private TextView aiServerUrlText;
    private TextView aiFeedTitleText;
    private TextView aiCrowdMetricsText;
    private TextView aiMovementStatusText;
    private TextView noAiAlertText;
    private TextView aiAlertTitleText;
    private TextView aiAlertMetaText;
    private TextView aiAlertDescriptionText;

    private ImageView aiLiveFeedImage;
    private ImageView aiAlertEvidenceImage;

    private MaterialButton configureServerButton;
    private MaterialButton sourceSimButton;
    private MaterialButton sourceWebcamButton;
    private MaterialButton toggleFeedModeButton;
    private MaterialButton toggleStreamPauseButton;
    private MaterialButton dismissAiAlertButton;
    private MaterialButton confirmAiAlertButton;
    private MaterialCardView aiAlertReviewCard;

    private FirebaseFirestore firestore;
    private FirebaseUser currentUser;

    private final Handler pollHandler = new Handler(Looper.getMainLooper());
    private boolean adminVerified = false;
    private boolean showHeatmap = false;
    private boolean pollingPaused = false;
    private AiBackendClient.AiThreatAlert activeAlert;
    private String lastEvidenceUrlLoaded = "";

    private final Runnable pollRunnable = new Runnable() {
        @Override
        public void run() {
            if (adminVerified && !pollingPaused) {
                refreshLiveSurveillance();
            }
            pollHandler.postDelayed(this, POLL_INTERVAL_MS);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_ai_surveillance);

        firestore = FirebaseFirestore.getInstance();
        currentUser = FirebaseAuth.getInstance().getCurrentUser();

        aiBackButton = findViewById(R.id.aiBackButton);
        aiServerStatusText = findViewById(R.id.aiServerStatusText);
        aiServerUrlText = findViewById(R.id.aiServerUrlText);
        aiFeedTitleText = findViewById(R.id.aiFeedTitleText);
        aiCrowdMetricsText = findViewById(R.id.aiCrowdMetricsText);
        aiMovementStatusText = findViewById(R.id.aiMovementStatusText);
        noAiAlertText = findViewById(R.id.noAiAlertText);
        aiAlertTitleText = findViewById(R.id.aiAlertTitleText);
        aiAlertMetaText = findViewById(R.id.aiAlertMetaText);
        aiAlertDescriptionText = findViewById(R.id.aiAlertDescriptionText);

        aiLiveFeedImage = findViewById(R.id.aiLiveFeedImage);
        aiAlertEvidenceImage = findViewById(R.id.aiAlertEvidenceImage);

        configureServerButton = findViewById(R.id.configureServerButton);
        sourceSimButton = findViewById(R.id.sourceSimButton);
        sourceWebcamButton = findViewById(R.id.sourceWebcamButton);
        toggleFeedModeButton = findViewById(R.id.toggleFeedModeButton);
        toggleStreamPauseButton = findViewById(R.id.toggleStreamPauseButton);
        dismissAiAlertButton = findViewById(R.id.dismissAiAlertButton);
        confirmAiAlertButton = findViewById(R.id.confirmAiAlertButton);
        aiAlertReviewCard = findViewById(R.id.aiAlertReviewCard);

        aiBackButton.setOnClickListener(view -> finish());
        updateServerUrlLabel();

        configureServerButton.setOnClickListener(view -> showServerConfigDialog());
        sourceSimButton.setOnClickListener(view -> switchVideoSource("simulation"));
        sourceWebcamButton.setOnClickListener(view -> switchVideoSource("0"));

        toggleFeedModeButton.setOnClickListener(view -> {
            showHeatmap = !showHeatmap;
            if (showHeatmap) {
                aiFeedTitleText.setText("LIVE FEED • CROWD DENSITY HEATMAP");
                toggleFeedModeButton.setText("SHOW TRACKING");
            } else {
                aiFeedTitleText.setText("LIVE FEED • TRACKING & THREATS");
                toggleFeedModeButton.setText("SHOW HEATMAP");
            }
            fetchCurrentFeedFrame();
        });

        toggleStreamPauseButton.setOnClickListener(view -> {
            pollingPaused = !pollingPaused;
            toggleStreamPauseButton.setText(pollingPaused ? "RESUME LIVE" : "PAUSE LIVE");
            if (!pollingPaused && adminVerified) {
                refreshLiveSurveillance();
            }
        });

        dismissAiAlertButton.setOnClickListener(view -> reviewActiveAlert(false));
        confirmAiAlertButton.setOnClickListener(view -> reviewActiveAlert(true));

        verifyAdminAccess();
    }

    @Override
    protected void onResume() {
        super.onResume();
        pollHandler.removeCallbacks(pollRunnable);
        if (adminVerified) {
            pollHandler.post(pollRunnable);
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        pollHandler.removeCallbacks(pollRunnable);
    }

    private void verifyAdminAccess() {
        if (currentUser == null) {
            showAccessDenied("Please login as administrator first");
            return;
        }

        firestore.collection("users")
                .document(currentUser.getUid())
                .get()
                .addOnSuccessListener(document -> {
                    String accountType = document.getString("accountType");
                    if ("admin".equalsIgnoreCase(accountType)) {
                        adminVerified = true;
                        refreshLiveSurveillance();
                        pollHandler.removeCallbacks(pollRunnable);
                        pollHandler.postDelayed(pollRunnable, POLL_INTERVAL_MS);
                    } else {
                        showAccessDenied("Administrator access required");
                    }
                })
                .addOnFailureListener(error ->
                        showAccessDenied("Unable to verify administrator access")
                );
    }

    private void showAccessDenied(String message) {
        adminVerified = false;
        aiServerStatusText.setText("Access denied");
        aiServerStatusText.setTextColor(Color.parseColor("#C62828"));
        aiMovementStatusText.setText(message);
        configureServerButton.setEnabled(false);
        sourceSimButton.setEnabled(false);
        sourceWebcamButton.setEnabled(false);
        toggleFeedModeButton.setEnabled(false);
        toggleStreamPauseButton.setEnabled(false);
    }

    private void updateServerUrlLabel() {
        aiServerUrlText.setText("Server: " + AiBackendClient.getServerUrl(this));
    }

    private void showServerConfigDialog() {
        EditText input = new EditText(this);
        input.setText(AiBackendClient.getServerUrl(this));
        input.setHint("http://192.168.1.10:8000");

        new AlertDialog.Builder(this)
                .setTitle("AI Vision Server URL")
                .setMessage("Use http://10.0.2.2:8000 for Android Emulator, or your PC's Wi-Fi IP for a real phone.")
                .setView(input)
                .setPositiveButton("Save", (dialog, which) -> {
                    AiBackendClient.setServerUrl(this, input.getText().toString());
                    updateServerUrlLabel();
                    lastEvidenceUrlLoaded = "";
                    refreshLiveSurveillance();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void switchVideoSource(String source) {
        aiServerStatusText.setText("Switching camera source to " + source + "...");
        AiBackendClient.switchSource(this, source, new AiBackendClient.ActionCallback() {
            @Override
            public void onSuccess(String message) {
                Toast.makeText(AiSurveillanceActivity.this, message, Toast.LENGTH_SHORT).show();
                refreshLiveSurveillance();
            }

            @Override
            public void onError(String message) {
                Toast.makeText(
                        AiSurveillanceActivity.this,
                        "Source switch failed: " + message,
                        Toast.LENGTH_LONG
                ).show();
            }
        });
    }

    private void refreshLiveSurveillance() {
        AiBackendClient.fetchStatus(this, new AiBackendClient.StatusCallback() {
            @Override
            public void onSuccess(AiBackendClient.AiStatus status) {
                aiServerStatusText.setText(
                        String.format(
                                Locale.getDefault(),
                                "Connected • %s (%s)",
                                status.cameraId,
                                status.engineMode
                        )
                );
                aiServerStatusText.setTextColor(Color.parseColor("#2E7D32"));

                aiCrowdMetricsText.setText(
                        String.format(
                                Locale.getDefault(),
                                "People: %d | Risk: %d/100 | Level: %s",
                                status.personCount,
                                status.riskScore,
                                status.crowdLevel
                        )
                );

                String motionText = status.movementAnomaly
                        ? "Movement ANOMALY detected"
                        : "Movement pattern normal";
                aiMovementStatusText.setText(
                        String.format(
                                Locale.getDefault(),
                                "%s • %.1f FPS • Pending alerts: %d",
                                motionText,
                                status.fps,
                                status.pendingReviewCount
                        )
                );
                aiMovementStatusText.setTextColor(
                        status.movementAnomaly
                                ? Color.parseColor("#C62828")
                                : Color.parseColor("#607D8B")
                );

                fetchCurrentFeedFrame();
                fetchPendingAlerts();
            }

            @Override
            public void onError(String message) {
                aiServerStatusText.setText("AI Server Offline (" + message + ")");
                aiServerStatusText.setTextColor(Color.parseColor("#C62828"));
            }
        });
    }

    private void fetchCurrentFeedFrame() {
        String endpoint = showHeatmap ? "/api/snapshot/heatmap" : "/api/snapshot/annotated";
        AiBackendClient.fetchSnapshot(this, endpoint, new AiBackendClient.BitmapCallback() {
            @Override
            public void onSuccess(android.graphics.Bitmap bitmap) {
                aiLiveFeedImage.setImageBitmap(bitmap);
            }

            @Override
            public void onError(String message) {
                // Keep previous frame visible if a single poll drops.
            }
        });
    }

    private void fetchPendingAlerts() {
        AiBackendClient.fetchAlerts(this, new AiBackendClient.AlertsCallback() {
            @Override
            public void onSuccess(List<AiBackendClient.AiThreatAlert> alerts) {
                AiBackendClient.AiThreatAlert nextPending = null;
                for (AiBackendClient.AiThreatAlert alert : alerts) {
                    if ("pending_review".equalsIgnoreCase(alert.reviewStatus)) {
                        nextPending = alert;
                        break;
                    }
                }

                if (nextPending == null) {
                    activeAlert = null;
                    aiAlertReviewCard.setVisibility(View.GONE);
                    noAiAlertText.setVisibility(View.VISIBLE);
                    noAiAlertText.setText("No pending AI threat alerts right now");
                    return;
                }

                displayPendingAlert(nextPending);
            }

            @Override
            public void onError(String message) {
                // Handled by status banner.
            }
        });
    }

    private void displayPendingAlert(AiBackendClient.AiThreatAlert alert) {
        activeAlert = alert;
        aiAlertTitleText.setText(alert.title);
        aiAlertMetaText.setText(
                String.format(
                        Locale.getDefault(),
                        "Confidence: %d%% | Camera: %s | People: %d | Risk: %d/100",
                        Math.round(alert.confidence * 100),
                        alert.cameraId,
                        alert.personCount,
                        alert.riskScore
                )
        );
        aiAlertDescriptionText.setText(alert.description);

        noAiAlertText.setVisibility(View.GONE);
        aiAlertReviewCard.setVisibility(View.VISIBLE);
        confirmAiAlertButton.setEnabled(true);
        dismissAiAlertButton.setEnabled(true);

        if (alert.snapshotUrl != null && !alert.snapshotUrl.equals(lastEvidenceUrlLoaded)) {
            lastEvidenceUrlLoaded = alert.snapshotUrl;
            AiBackendClient.fetchSnapshot(
                    this,
                    alert.snapshotUrl,
                    new AiBackendClient.BitmapCallback() {
                        @Override
                        public void onSuccess(android.graphics.Bitmap bitmap) {
                            aiAlertEvidenceImage.setImageBitmap(bitmap);
                        }

                        @Override
                        public void onError(String message) {
                            // Ignore transient image error.
                        }
                    }
            );
        }
    }

    private void reviewActiveAlert(boolean confirmAndDispatch) {
        if (activeAlert == null) {
            return;
        }
        AiBackendClient.AiThreatAlert targetAlert = activeAlert;
        String decision = confirmAndDispatch ? "confirmed" : "dismissed";

        confirmAiAlertButton.setEnabled(false);
        dismissAiAlertButton.setEnabled(false);

        AiBackendClient.reviewAlert(
                this,
                targetAlert.id,
                decision,
                new AiBackendClient.ActionCallback() {
                    @Override
                    public void onSuccess(String message) {
                        if (confirmAndDispatch) {
                            dispatchAlertToFirestore(targetAlert);
                        } else {
                            Toast.makeText(
                                    AiSurveillanceActivity.this,
                                    "AI alert dismissed",
                                    Toast.LENGTH_SHORT
                            ).show();
                            activeAlert = null;
                            lastEvidenceUrlLoaded = "";
                            fetchPendingAlerts();
                        }
                    }

                    @Override
                    public void onError(String message) {
                        confirmAiAlertButton.setEnabled(true);
                        dismissAiAlertButton.setEnabled(true);
                        Toast.makeText(
                                AiSurveillanceActivity.this,
                                "Review failed: " + message,
                                Toast.LENGTH_LONG
                        ).show();
                    }
                }
        );
    }

    private void dispatchAlertToFirestore(AiBackendClient.AiThreatAlert alert) {
        Map<String, Object> reportData = new HashMap<>();
        reportData.put("category", "AI Alert: " + alert.title);
        reportData.put(
                "description",
                alert.description
                        + "\nCamera: " + alert.cameraId
                        + " | AI Confidence: " + Math.round(alert.confidence * 100) + "%"
                        + " | Visible People: " + alert.personCount
                        + " | Crowd Risk: " + alert.riskScore + "/100"
        );
        reportData.put("anonymous", false);
        reportData.put("source", "ai_vision");
        reportData.put("aiAlertId", alert.id);
        reportData.put("aiEventType", alert.eventType);
        reportData.put("aiConfidence", alert.confidence);
        reportData.put("cameraId", alert.cameraId);
        reportData.put("personCount", alert.personCount);
        reportData.put("riskScore", alert.riskScore);
        reportData.put("status", "pending");
        reportData.put("reportedAt", FieldValue.serverTimestamp());
        reportData.put("reporterEmail", "ai-vision@" + alert.cameraId.toLowerCase(Locale.US));
        if (currentUser != null) {
            reportData.put("verifiedByAdmin", currentUser.getUid());
        }
        if (alert.latitude != 0.0 || alert.longitude != 0.0) {
            reportData.put("location", new GeoPoint(alert.latitude, alert.longitude));
            reportData.put("accuracy", 5.0);
        }

        firestore.collection("incidentReports")
                .add(reportData)
                .addOnSuccessListener(ref -> {
                    Toast.makeText(
                            AiSurveillanceActivity.this,
                            "Dispatched to Incident Reports & Volunteers",
                            Toast.LENGTH_LONG
                    ).show();
                    activeAlert = null;
                    lastEvidenceUrlLoaded = "";
                    fetchPendingAlerts();
                })
                .addOnFailureListener(error -> {
                    confirmAiAlertButton.setEnabled(true);
                    dismissAiAlertButton.setEnabled(true);
                    Toast.makeText(
                            AiSurveillanceActivity.this,
                            "Firestore dispatch failed: " + error.getMessage(),
                            Toast.LENGTH_LONG
                    ).show();
                });
    }
}
