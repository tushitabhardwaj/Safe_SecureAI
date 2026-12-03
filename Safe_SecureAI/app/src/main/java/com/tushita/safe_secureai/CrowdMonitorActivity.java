package com.tushita.safe_secureai;

import android.Manifest;
import android.annotation.SuppressLint;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.location.Location;
import android.os.Bundle;
import android.widget.ProgressBar;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;


import com.google.android.gms.location.FusedLocationProviderClient;
import com.google.android.gms.location.LocationServices;
import com.google.android.gms.location.Priority;
import com.google.android.material.button.MaterialButton;
import com.google.firebase.Timestamp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.GeoPoint;
import com.google.firebase.firestore.QueryDocumentSnapshot;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import com.google.android.gms.tasks.CancellationTokenSource;

public class CrowdMonitorActivity extends AppCompatActivity {

    private static final int ACTION_ANALYSE = 1;
    private static final int ACTION_SUBMIT = 2;

    private TextView crowdBackButton;
    private TextView crowdRiskLevelText;
    private TextView crowdRiskScoreText;
    private TextView crowdLocationText;
    private ProgressBar crowdRiskProgress;
    private RadioGroup crowdConditionGroup;
    private MaterialButton analyseCrowdButton;
    private MaterialButton submitCrowdReportButton;

    private FirebaseFirestore firestore;
    private FusedLocationProviderClient locationClient;

    private Location currentLocation;
    private int pendingAction = 0;

    private final ActivityResultLauncher<String[]> permissionLauncher =
            registerForActivityResult(
                    new ActivityResultContracts.RequestMultiplePermissions(),
                    result -> {
                        Boolean fineGranted =
                                result.get(Manifest.permission.ACCESS_FINE_LOCATION);

                        Boolean coarseGranted =
                                result.get(Manifest.permission.ACCESS_COARSE_LOCATION);

                        if (Boolean.TRUE.equals(fineGranted)
                                || Boolean.TRUE.equals(coarseGranted)) {
                            captureCurrentLocation();
                        } else {
                            resetButtons();

                            Toast.makeText(
                                    this,
                                    "Location permission is required",
                                    Toast.LENGTH_LONG
                            ).show();
                        }
                    }
            );

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_crowd_monitor);

        firestore = FirebaseFirestore.getInstance();
        locationClient =
                LocationServices.getFusedLocationProviderClient(this);

        crowdBackButton = findViewById(R.id.crowdBackButton);
        crowdRiskLevelText =
                findViewById(R.id.crowdRiskLevelText);
        crowdRiskScoreText =
                findViewById(R.id.crowdRiskScoreText);
        crowdLocationText =
                findViewById(R.id.crowdLocationText);
        crowdRiskProgress =
                findViewById(R.id.crowdRiskProgress);
        crowdConditionGroup =
                findViewById(R.id.crowdConditionGroup);
        analyseCrowdButton =
                findViewById(R.id.analyseCrowdButton);
        submitCrowdReportButton =
                findViewById(R.id.submitCrowdReportButton);

        crowdBackButton.setOnClickListener(view -> finish());

        analyseCrowdButton.setOnClickListener(view -> {
            pendingAction = ACTION_ANALYSE;
            checkPermissionAndCaptureLocation();
        });

        submitCrowdReportButton.setOnClickListener(view -> {
            if (crowdConditionGroup.getCheckedRadioButtonId() == -1) {
                Toast.makeText(
                        this,
                        "Select the current crowd condition",
                        Toast.LENGTH_SHORT
                ).show();
                return;
            }

            pendingAction = ACTION_SUBMIT;
            checkPermissionAndCaptureLocation();
        });
    }

    private void checkPermissionAndCaptureLocation() {
        boolean fineGranted =
                ContextCompat.checkSelfPermission(
                        this,
                        Manifest.permission.ACCESS_FINE_LOCATION
                ) == PackageManager.PERMISSION_GRANTED;

        boolean coarseGranted =
                ContextCompat.checkSelfPermission(
                        this,
                        Manifest.permission.ACCESS_COARSE_LOCATION
                ) == PackageManager.PERMISSION_GRANTED;

        if (fineGranted || coarseGranted) {
            captureCurrentLocation();
        } else {
            permissionLauncher.launch(
                    new String[]{
                            Manifest.permission.ACCESS_FINE_LOCATION,
                            Manifest.permission.ACCESS_COARSE_LOCATION
                    }
            );
        }
    }

    @SuppressLint("MissingPermission")
    private void captureCurrentLocation() {
        setLoadingState();

        CancellationTokenSource tokenSource =
                new CancellationTokenSource();

        locationClient.getCurrentLocation(
                        Priority.PRIORITY_HIGH_ACCURACY,
                        tokenSource.getToken()
                )
                .addOnSuccessListener(location -> {
                    if (location == null) {
                        resetButtons();

                        Toast.makeText(
                                this,
                                "Turn on GPS and try again",
                                Toast.LENGTH_LONG
                        ).show();
                        return;
                    }

                    currentLocation = location;

                    crowdLocationText.setText(
                            String.format(
                                    Locale.getDefault(),
                                    "Location: %.5f, %.5f",
                                    location.getLatitude(),
                                    location.getLongitude()
                            )
                    );

                    performPendingAction();
                })
                .addOnFailureListener(error -> {
                    resetButtons();

                    Toast.makeText(
                            this,
                            "Unable to capture current location",
                            Toast.LENGTH_LONG
                    ).show();
                });
    }

    private void performPendingAction() {
        int action = pendingAction;
        pendingAction = 0;

        if (action == ACTION_ANALYSE) {
            analyseNearbyCrowdRisk();
        } else if (action == ACTION_SUBMIT) {
            submitCrowdObservation();
        } else {
            resetButtons();
        }
    }

    private void submitCrowdObservation() {
        FirebaseUser user =
                FirebaseAuth.getInstance().getCurrentUser();

        if (user == null || currentLocation == null) {
            resetButtons();
            return;
        }

        int selectedId =
                crowdConditionGroup.getCheckedRadioButtonId();

        RadioButton selectedButton = findViewById(selectedId);
        String condition =
                selectedButton.getText().toString();

        int riskScore = getSelectedRiskScore(selectedId);

        Map<String, Object> reportData = new HashMap<>();

        reportData.put("userId", user.getUid());
        reportData.put("condition", condition);
        reportData.put("riskScore", riskScore);
        reportData.put(
                "location",
                new GeoPoint(
                        currentLocation.getLatitude(),
                        currentLocation.getLongitude()
                )
        );
        reportData.put(
                "accuracy",
                currentLocation.getAccuracy()
        );
        reportData.put(
                "reportedAt",
                FieldValue.serverTimestamp()
        );

        firestore.collection("crowdReports")
                .add(reportData)
                .addOnSuccessListener(reference -> {
                    resetButtons();
                    crowdConditionGroup.clearCheck();

                    Toast.makeText(
                            this,
                            "Crowd observation submitted",
                            Toast.LENGTH_LONG
                    ).show();

                    showRiskLevel(riskScore, 1);
                })
                .addOnFailureListener(error -> {
                    resetButtons();

                    Toast.makeText(
                            this,
                            "Submission failed: "
                                    + error.getMessage(),
                            Toast.LENGTH_LONG
                    ).show();
                });
    }

    private int getSelectedRiskScore(int selectedId) {
        if (selectedId == R.id.normalCrowdRadio) {
            return 20;
        }

        if (selectedId == R.id.moderateCrowdRadio) {
            return 45;
        }

        if (selectedId == R.id.highCrowdRadio) {
            return 75;
        }

        return 95;
    }

    private void analyseNearbyCrowdRisk() {
        if (currentLocation == null) {
            resetButtons();
            return;
        }

        firestore.collection("crowdReports")
                .limit(100)
                .get()
                .addOnSuccessListener(querySnapshot -> {
                    long currentTime =
                            System.currentTimeMillis();

                    int totalScore = 0;
                    int nearbyReportCount = 0;

                    for (QueryDocumentSnapshot document :
                            querySnapshot) {

                        GeoPoint reportLocation =
                                document.getGeoPoint("location");

                        Timestamp reportedAt =
                                document.getTimestamp("reportedAt");

                        Long riskScore =
                                document.getLong("riskScore");

                        if (reportLocation == null
                                || reportedAt == null
                                || riskScore == null) {
                            continue;
                        }

                        long reportAge =
                                currentTime
                                        - reportedAt.toDate().getTime();

                        boolean recentReport =
                                reportAge <= 60 * 60 * 1000;

                        double distance =
                                calculateDistanceInKm(
                                        currentLocation.getLatitude(),
                                        currentLocation.getLongitude(),
                                        reportLocation.getLatitude(),
                                        reportLocation.getLongitude()
                                );

                        if (recentReport && distance <= 2.0) {
                            totalScore += riskScore.intValue();
                            nearbyReportCount++;
                        }
                    }

                    resetButtons();

                    if (nearbyReportCount == 0) {
                        showRiskLevel(10, 0);

                        Toast.makeText(
                                this,
                                "No recent crowd reports within 2 km",
                                Toast.LENGTH_LONG
                        ).show();
                        return;
                    }

                    int averageRisk =
                            totalScore / nearbyReportCount;

                    showRiskLevel(
                            averageRisk,
                            nearbyReportCount
                    );
                })
                .addOnFailureListener(error -> {
                    resetButtons();

                    Toast.makeText(
                            this,
                            "Risk analysis failed: "
                                    + error.getMessage(),
                            Toast.LENGTH_LONG
                    ).show();
                });
    }

    private void showRiskLevel(
            int riskScore,
            int reportCount
    ) {
        String riskLevel;
        int riskColor;

        if (riskScore <= 30) {
            riskLevel = reportCount == 0
                    ? "LOW • LIMITED DATA"
                    : "LOW";
            riskColor = Color.parseColor("#2E7D32");

        } else if (riskScore <= 60) {
            riskLevel = "MODERATE";
            riskColor = Color.parseColor("#F9A825");

        } else if (riskScore <= 85) {
            riskLevel = "HIGH";
            riskColor = Color.parseColor("#EF6C00");

        } else {
            riskLevel = "CRITICAL";
            riskColor = Color.parseColor("#C62828");
        }

        crowdRiskLevelText.setText(riskLevel);
        crowdRiskLevelText.setTextColor(riskColor);

        crowdRiskScoreText.setText(
                "Risk score: "
                        + riskScore
                        + "/100 • "
                        + reportCount
                        + " nearby report(s)"
        );

        crowdRiskProgress.setProgress(riskScore);
        crowdRiskProgress.setProgressTintList(
                ColorStateList.valueOf(riskColor)
        );
    }

    private double calculateDistanceInKm(
            double latitude1,
            double longitude1,
            double latitude2,
            double longitude2
    ) {
        float[] result = new float[1];

        Location.distanceBetween(
                latitude1,
                longitude1,
                latitude2,
                longitude2,
                result
        );

        return result[0] / 1000.0;
    }

    private void setLoadingState() {
        analyseCrowdButton.setEnabled(false);
        submitCrowdReportButton.setEnabled(false);

        if (pendingAction == ACTION_ANALYSE) {
            analyseCrowdButton.setText("ANALYSING...");
        } else {
            submitCrowdReportButton.setText("SUBMITTING...");
        }
    }

    private void resetButtons() {
        analyseCrowdButton.setEnabled(true);
        submitCrowdReportButton.setEnabled(true);

        analyseCrowdButton.setText(
                "ANALYSE NEARBY CROWD RISK"
        );

        submitCrowdReportButton.setText(
                "SUBMIT CROWD OBSERVATION"
        );
    }
}