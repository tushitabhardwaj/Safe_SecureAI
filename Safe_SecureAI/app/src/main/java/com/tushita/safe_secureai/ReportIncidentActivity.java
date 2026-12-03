package com.tushita.safe_secureai;

import android.Manifest;
import android.annotation.SuppressLint;
import android.content.pm.PackageManager;
import android.location.Location;
import android.os.Bundle;
import android.widget.CheckBox;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.google.android.gms.tasks.CancellationTokenSource;
import com.google.android.gms.location.FusedLocationProviderClient;
import com.google.android.gms.location.LocationServices;
import com.google.android.gms.location.Priority;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.GeoPoint;

import java.util.HashMap;
import java.util.Map;

public class ReportIncidentActivity extends AppCompatActivity {

    private TextView reportBackButton;
    private TextView incidentLocationText;
    private RadioGroup incidentCategoryGroup;
    private TextInputEditText incidentDescriptionInput;
    private CheckBox anonymousReportCheckBox;
    private MaterialButton captureIncidentLocationButton;
    private MaterialButton submitIncidentButton;

    private FirebaseFirestore firestore;
    private FusedLocationProviderClient locationClient;

    private Location capturedLocation;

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
                            Toast.makeText(
                                    this,
                                    "Location permission was denied",
                                    Toast.LENGTH_LONG
                            ).show();
                        }
                    }
            );

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_report_incident);

        Toast.makeText(
                this,
                "Incident screen opened",
                Toast.LENGTH_LONG
        ).show();

        firestore = FirebaseFirestore.getInstance();
        locationClient =
                LocationServices.getFusedLocationProviderClient(this);

        reportBackButton = findViewById(R.id.reportBackButton);
        incidentLocationText =
                findViewById(R.id.incidentLocationText);
        incidentCategoryGroup =
                findViewById(R.id.incidentCategoryGroup);
        incidentDescriptionInput =
                findViewById(R.id.incidentDescriptionInput);
        anonymousReportCheckBox =
                findViewById(R.id.anonymousReportCheckBox);
        captureIncidentLocationButton =
                findViewById(R.id.captureIncidentLocationButton);
        submitIncidentButton =
                findViewById(R.id.submitIncidentButton);

        reportBackButton.setOnClickListener(view -> finish());

        captureIncidentLocationButton.setOnClickListener(
                view -> checkPermissionAndCaptureLocation()
        );

        submitIncidentButton.setOnClickListener(
                view -> validateAndSubmitReport()
        );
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
        captureIncidentLocationButton.setEnabled(false);
        captureIncidentLocationButton.setText("CAPTURING LOCATION...");

        CancellationTokenSource tokenSource =
                new CancellationTokenSource();

        locationClient.getCurrentLocation(
                        Priority.PRIORITY_HIGH_ACCURACY,
                        tokenSource.getToken()
                )
                .addOnSuccessListener(location -> {
                    captureIncidentLocationButton.setEnabled(true);
                    captureIncidentLocationButton.setText(
                            "CAPTURE CURRENT LOCATION"
                    );

                    if (location == null) {
                        Toast.makeText(
                                this,
                                "Turn on GPS and try again",
                                Toast.LENGTH_LONG
                        ).show();
                        return;
                    }

                    capturedLocation = location;

                    incidentLocationText.setText(
                            "Location captured: "
                                    + String.format(
                                    java.util.Locale.getDefault(),
                                    "%.5f, %.5f",
                                    location.getLatitude(),
                                    location.getLongitude()
                            )
                    );
                })
                .addOnFailureListener(error -> {
                    captureIncidentLocationButton.setEnabled(true);
                    captureIncidentLocationButton.setText(
                            "CAPTURE CURRENT LOCATION"
                    );

                    Toast.makeText(
                            this,
                            "Unable to capture location",
                            Toast.LENGTH_LONG
                    ).show();
                });
    }

    private void validateAndSubmitReport() {
        int selectedCategoryId =
                incidentCategoryGroup.getCheckedRadioButtonId();

        String description =
                incidentDescriptionInput.getText() == null
                        ? ""
                        : incidentDescriptionInput
                        .getText()
                        .toString()
                        .trim();

        if (selectedCategoryId == -1) {
            Toast.makeText(
                    this,
                    "Select an incident category",
                    Toast.LENGTH_SHORT
            ).show();
            return;
        }

        if (description.length() < 10) {
            incidentDescriptionInput.setError(
                    "Enter at least 10 characters"
            );
            return;
        }

        RadioButton selectedRadio =
                findViewById(selectedCategoryId);

        String category =
                selectedRadio.getText().toString();

        submitIncidentReport(category, description);
    }

    private void submitIncidentReport(
            String category,
            String description
    ) {
        FirebaseUser currentUser =
                FirebaseAuth.getInstance().getCurrentUser();

        if (currentUser == null) {
            Toast.makeText(
                    this,
                    "Please login before submitting a report",
                    Toast.LENGTH_LONG
            ).show();
            return;
        }

        boolean anonymous =
                anonymousReportCheckBox.isChecked();

        Map<String, Object> reportData = new HashMap<>();

        reportData.put("category", category);
        reportData.put("description", description);
        reportData.put("anonymous", anonymous);
        reportData.put("status", "pending");
        reportData.put("reportedAt", FieldValue.serverTimestamp());

        if (!anonymous) {
            reportData.put("reporterId", currentUser.getUid());
            reportData.put("reporterEmail", currentUser.getEmail());
        }

        if (capturedLocation != null) {
            reportData.put(
                    "location",
                    new GeoPoint(
                            capturedLocation.getLatitude(),
                            capturedLocation.getLongitude()
                    )
            );

            reportData.put(
                    "accuracy",
                    capturedLocation.getAccuracy()
            );
        }

        submitIncidentButton.setEnabled(false);
        submitIncidentButton.setText("SUBMITTING...");

        firestore.collection("incidentReports")
                .add(reportData)
                .addOnSuccessListener(documentReference -> {
                    submitIncidentButton.setEnabled(true);
                    submitIncidentButton.setText(
                            "SUBMIT INCIDENT REPORT"
                    );

                    Toast.makeText(
                            this,
                            "Incident report submitted successfully",
                            Toast.LENGTH_LONG
                    ).show();

                    finish();
                })
                .addOnFailureListener(error -> {
                    submitIncidentButton.setEnabled(true);
                    submitIncidentButton.setText(
                            "SUBMIT INCIDENT REPORT"
                    );

                    Toast.makeText(
                            this,
                            "Report failed: " + error.getMessage(),
                            Toast.LENGTH_LONG
                    ).show();
                });
    }
}