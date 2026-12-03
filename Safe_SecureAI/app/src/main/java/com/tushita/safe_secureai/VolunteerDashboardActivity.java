package com.tushita.safe_secureai;

import android.Manifest;
import android.annotation.SuppressLint;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.location.Location;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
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
import com.google.android.material.card.MaterialCardView;
import com.google.firebase.Timestamp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.GeoPoint;
import com.google.firebase.firestore.QueryDocumentSnapshot;

import java.text.SimpleDateFormat;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

public class VolunteerDashboardActivity extends AppCompatActivity {

    private TextView volunteerBackButton;
    private TextView volunteerStatusText;
    private TextView volunteerInfoText;
    private TextView noIncidentText;
    private TextView incidentCategoryText;
    private TextView incidentDetailsText;
    private TextView incidentTimeText;
    private TextView incidentDistanceText;

    private MaterialButton loadNearbyIncidentButton;
    private MaterialButton openIncidentMapButton;
    private MaterialButton acceptIncidentButton;
    private MaterialCardView activeIncidentCard;

    private FirebaseFirestore firestore;
    private FirebaseUser currentUser;
    private FusedLocationProviderClient locationClient;

    private Location volunteerLocation;
    private String selectedIncidentId;
    private GeoPoint selectedIncidentLocation;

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
                            captureLocationAndLoadIncidents();
                        } else {
                            resetLoadButton();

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
        setContentView(R.layout.activity_volunteer_dashboard);

        firestore = FirebaseFirestore.getInstance();
        currentUser = FirebaseAuth.getInstance().getCurrentUser();
        locationClient =
                LocationServices.getFusedLocationProviderClient(this);

        volunteerBackButton =
                findViewById(R.id.volunteerBackButton);
        volunteerStatusText =
                findViewById(R.id.volunteerStatusText);
        volunteerInfoText =
                findViewById(R.id.volunteerInfoText);
        noIncidentText = findViewById(R.id.noIncidentText);
        incidentCategoryText =
                findViewById(R.id.incidentCategoryText);
        incidentDetailsText =
                findViewById(R.id.incidentDetailsText);
        incidentTimeText =
                findViewById(R.id.incidentTimeText);
        incidentDistanceText =
                findViewById(R.id.incidentDistanceText);

        loadNearbyIncidentButton =
                findViewById(R.id.loadNearbyIncidentButton);
        openIncidentMapButton =
                findViewById(R.id.openIncidentMapButton);
        acceptIncidentButton =
                findViewById(R.id.acceptIncidentButton);
        activeIncidentCard =
                findViewById(R.id.activeIncidentCard);

        volunteerBackButton.setOnClickListener(view -> finish());

        loadNearbyIncidentButton.setOnClickListener(
                view -> checkLocationPermission()
        );

        openIncidentMapButton.setOnClickListener(
                view -> openIncidentLocation()
        );

        acceptIncidentButton.setOnClickListener(
                view -> acceptIncident()
        );

        checkVolunteerVerification();
    }

    private void checkVolunteerVerification() {
        if (currentUser == null) {
            volunteerStatusText.setText("Login required");
            volunteerInfoText.setText(
                    "Please login to access volunteer services."
            );
            return;
        }

        firestore.collection("users")
                .document(currentUser.getUid())
                .get()
                .addOnSuccessListener(document ->
                        updateVolunteerAccess(document)
                )
                .addOnFailureListener(error -> {
                    volunteerStatusText.setText(
                            "Unable to verify account"
                    );

                    volunteerInfoText.setText(
                            "Check your internet connection and try again."
                    );
                });
    }

    private void updateVolunteerAccess(
            DocumentSnapshot document
    ) {
        String accountType =
                document.getString("accountType");

        Boolean verifiedVolunteer =
                document.getBoolean("verifiedVolunteer");

        boolean isVolunteer =
                "volunteer".equalsIgnoreCase(accountType);

        boolean isVerified =
                Boolean.TRUE.equals(verifiedVolunteer);

        if (!isVolunteer) {
            volunteerStatusText.setText(
                    "Volunteer account required"
            );

            volunteerInfoText.setText(
                    "Register as a volunteer to access this module."
            );

            loadNearbyIncidentButton.setEnabled(false);
            return;
        }

        if (!isVerified) {
            volunteerStatusText.setText(
                    "Verification pending"
            );

            volunteerInfoText.setText(
                    "Your volunteer profile must be verified before "
                            + "you can access incident reports."
            );

            loadNearbyIncidentButton.setEnabled(false);
            return;
        }

        volunteerStatusText.setText("Verified volunteer");
        volunteerStatusText.setTextColor(
                getColor(android.R.color.holo_green_dark)
        );

        volunteerInfoText.setText(
                "You can view nearby active incidents and respond safely."
        );

        loadNearbyIncidentButton.setEnabled(true);
    }

    private void checkLocationPermission() {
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
            captureLocationAndLoadIncidents();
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
    private void captureLocationAndLoadIncidents() {
        loadNearbyIncidentButton.setEnabled(false);
        loadNearbyIncidentButton.setText(
                "FINDING INCIDENTS..."
        );

        CancellationTokenSource tokenSource =
                new CancellationTokenSource();

        locationClient.getCurrentLocation(
                        Priority.PRIORITY_HIGH_ACCURACY,
                        tokenSource.getToken()
                )
                .addOnSuccessListener(location -> {
                    if (location == null) {
                        resetLoadButton();

                        Toast.makeText(
                                this,
                                "Turn on GPS and try again",
                                Toast.LENGTH_LONG
                        ).show();
                        return;
                    }

                    volunteerLocation = location;
                    loadNearestIncident();
                })
                .addOnFailureListener(error -> {
                    resetLoadButton();

                    Toast.makeText(
                            this,
                            "Unable to get current location",
                            Toast.LENGTH_LONG
                    ).show();
                });
    }

    private void loadNearestIncident() {
        firestore.collection("incidentReports")
                .limit(100)
                .get()
                .addOnSuccessListener(querySnapshot -> {
                    QueryDocumentSnapshot nearestIncident = null;
                    double nearestDistance = Double.MAX_VALUE;

                    long currentTime = System.currentTimeMillis();

                    for (QueryDocumentSnapshot document :
                            querySnapshot) {

                        String status =
                                document.getString("status");

                        GeoPoint location =
                                document.getGeoPoint("location");

                        Timestamp reportedAt =
                                document.getTimestamp("reportedAt");

                        if (status == null) {
                            status = "pending";
                        }

                        if (!"pending".equalsIgnoreCase(status)
                                || location == null
                                || reportedAt == null) {
                            continue;
                        }

                        long reportAge =
                                currentTime
                                        - reportedAt.toDate().getTime();

                        if (reportAge > 24 * 60 * 60 * 1000) {
                            continue;
                        }

                        double distance =
                                calculateDistanceInKm(
                                        volunteerLocation.getLatitude(),
                                        volunteerLocation.getLongitude(),
                                        location.getLatitude(),
                                        location.getLongitude()
                                );

                        if (distance <= 20.0
                                && distance < nearestDistance) {
                            nearestDistance = distance;
                            nearestIncident = document;
                        }
                    }

                    resetLoadButton();

                    if (nearestIncident == null) {
                        activeIncidentCard.setVisibility(View.GONE);
                        noIncidentText.setVisibility(View.VISIBLE);
                        noIncidentText.setText(
                                "No active incident found within 20 km"
                        );
                        return;
                    }

                    displayIncident(
                            nearestIncident,
                            nearestDistance
                    );
                })
                .addOnFailureListener(error -> {
                    resetLoadButton();

                    Toast.makeText(
                            this,
                            "Unable to load incidents: "
                                    + error.getMessage(),
                            Toast.LENGTH_LONG
                    ).show();
                });
    }

    private void displayIncident(
            QueryDocumentSnapshot document,
            double distance
    ) {
        selectedIncidentId = document.getId();
        selectedIncidentLocation =
                document.getGeoPoint("location");

        String category = document.getString("category");
        String description =
                document.getString("description");

        Timestamp reportedAt =
                document.getTimestamp("reportedAt");

        if (category == null) {
            category = "Safety incident";
        }

        if (description == null) {
            description = "No description available";
        }

        incidentCategoryText.setText(category);
        incidentDetailsText.setText(description);

        incidentDistanceText.setText(
                String.format(
                        Locale.getDefault(),
                        "Distance: %.2f km away",
                        distance
                )
        );

        if (reportedAt != null) {
            SimpleDateFormat formatter =
                    new SimpleDateFormat(
                            "dd MMM yyyy, hh:mm a",
                            Locale.getDefault()
                    );

            incidentTimeText.setText(
                    "Reported: "
                            + formatter.format(
                            reportedAt.toDate()
                    )
            );
        }

        noIncidentText.setVisibility(View.GONE);
        activeIncidentCard.setVisibility(View.VISIBLE);
        acceptIncidentButton.setEnabled(true);
        acceptIncidentButton.setText(
                "ACCEPT RESPONSE REQUEST"
        );
    }

    private void openIncidentLocation() {
        if (selectedIncidentLocation == null) {
            Toast.makeText(
                    this,
                    "Incident location unavailable",
                    Toast.LENGTH_SHORT
            ).show();
            return;
        }

        Uri mapUri = Uri.parse(
                "https://maps.google.com/?q="
                        + selectedIncidentLocation.getLatitude()
                        + ","
                        + selectedIncidentLocation.getLongitude()
        );

        Intent intent = new Intent(
                Intent.ACTION_VIEW,
                mapUri
        );

        startActivity(intent);
    }

    private void acceptIncident() {
        if (selectedIncidentId == null
                || currentUser == null) {
            return;
        }

        acceptIncidentButton.setEnabled(false);
        acceptIncidentButton.setText("ACCEPTING...");

        Map<String, Object> updates = new HashMap<>();

        updates.put("status", "accepted");
        updates.put(
                "assignedVolunteerId",
                currentUser.getUid()
        );
        updates.put(
                "acceptedAt",
                FieldValue.serverTimestamp()
        );

        firestore.collection("incidentReports")
                .document(selectedIncidentId)
                .update(updates)
                .addOnSuccessListener(unused -> {
                    acceptIncidentButton.setText(
                            "RESPONSE ACCEPTED"
                    );

                    Toast.makeText(
                            this,
                            "Incident response accepted",
                            Toast.LENGTH_LONG
                    ).show();
                })
                .addOnFailureListener(error -> {
                    acceptIncidentButton.setEnabled(true);
                    acceptIncidentButton.setText(
                            "ACCEPT RESPONSE REQUEST"
                    );

                    Toast.makeText(
                            this,
                            "Unable to accept incident: "
                                    + error.getMessage(),
                            Toast.LENGTH_LONG
                    ).show();
                });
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

    private void resetLoadButton() {
        loadNearbyIncidentButton.setEnabled(true);
        loadNearbyIncidentButton.setText(
                "FIND ACTIVE INCIDENTS"
        );
    }
}