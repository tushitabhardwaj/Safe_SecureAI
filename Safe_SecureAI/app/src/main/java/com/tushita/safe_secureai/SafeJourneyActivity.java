package com.tushita.safe_secureai;

import java.util.ArrayList;
import java.util.List;
import android.app.AlertDialog;
import android.net.Uri;
import android.os.Build;

import androidx.core.app.ActivityCompat;
import android.Manifest;
import android.content.pm.PackageManager;
import android.location.Location;
import android.os.Bundle;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.google.android.gms.location.FusedLocationProviderClient;
import com.google.android.gms.location.LocationServices;
import com.google.android.gms.location.Priority;
import com.google.android.gms.tasks.CancellationTokenSource;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.Map;


import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.GeoPoint;

import java.util.HashMap;

import android.annotation.SuppressLint;
import android.os.Looper;

import com.google.android.gms.location.LocationCallback;
import com.google.android.gms.location.LocationRequest;
import com.google.android.gms.location.LocationResult;

import android.content.Intent;
public class SafeJourneyActivity extends AppCompatActivity {

    private MaterialButton shareTrackingButton;
    private String secondTrustedContact = "";
    private String thirdTrustedContact = "";
    private Location latestKnownLocation;

    private LocationCallback locationCallback;
    private boolean isTracking = false;

    private String currentJourneyId = null;

    private TextInputEditText destinationInput, travelTimeInput;
    private TextView backButton, trustedContactText;
    private TextView journeyDestinationText, journeyStatusText;
    private MaterialButton startJourneyButton;
    private MaterialButton reachedSafelyButton, journeySosButton;
    private LinearLayout activeJourneySection;

    private FirebaseAuth firebaseAuth;
    private FirebaseFirestore firestore;
    private FusedLocationProviderClient locationClient;

    private String trustedContact = "";

    private final ActivityResultLauncher<String[]>
            locationPermissionLauncher =
            registerForActivityResult(
                    new ActivityResultContracts.RequestMultiplePermissions(),
                    this::handleLocationPermissionResult
            );

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_safe_journey);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                && ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
        ) != PackageManager.PERMISSION_GRANTED) {

            ActivityCompat.requestPermissions(
                    this,
                    new String[]{
                            Manifest.permission.POST_NOTIFICATIONS
                    },
                    2001
            );
        }

        firebaseAuth = FirebaseAuth.getInstance();
        firestore = FirebaseFirestore.getInstance();

        locationClient =
                LocationServices.getFusedLocationProviderClient(this);

        destinationInput = findViewById(R.id.destinationInput);
        shareTrackingButton = findViewById(R.id.shareTrackingButton);
        travelTimeInput = findViewById(R.id.travelTimeInput);
        backButton = findViewById(R.id.backButton);
        trustedContactText = findViewById(R.id.trustedContactText);

        journeyDestinationText =
                findViewById(R.id.journeyDestinationText);

        journeyStatusText =
                findViewById(R.id.journeyStatusText);

        startJourneyButton =
                findViewById(R.id.startJourneyButton);

        reachedSafelyButton =
                findViewById(R.id.reachedSafelyButton);

        journeySosButton =
                findViewById(R.id.journeySosButton);

        activeJourneySection =
                findViewById(R.id.activeJourneySection);

        backButton.setOnClickListener(view -> finish());

        loadTrustedContact();

        startJourneyButton.setOnClickListener(
                view -> validateJourney()
        );

        reachedSafelyButton.setOnClickListener(
                view -> completeJourney()
        );

        journeySosButton.setOnClickListener(
                view -> showEmergencyOptions()
        );
        shareTrackingButton.setOnClickListener(view -> shareTrackingCode());
    }

    private void loadTrustedContact() {
        FirebaseUser user = firebaseAuth.getCurrentUser();

        if (user == null) {
            trustedContactText.setText(
                    "Trusted contact unavailable"
            );
            return;
        }

        firestore.collection("users")
                .document(user.getUid())
                .get()
                .addOnSuccessListener(document -> {
                    trustedContact =
                            document.getString("emContact");

                    if (trustedContact == null
                            || trustedContact.isEmpty()) {

                        // Try the original field name
                        trustedContact =
                                document.getString("emergencyContact");
                        Object contactsObject =
                                document.get("trustedContacts");

                        if (contactsObject instanceof Map) {
                            Map<?, ?> contacts =
                                    (Map<?, ?>) contactsObject;

                            Object secondPhone =
                                    contacts.get("secondPhone");

                            Object thirdPhone =
                                    contacts.get("thirdPhone");

                            if (secondPhone != null) {
                                secondTrustedContact =
                                        String.valueOf(secondPhone);
                            }

                            if (thirdPhone != null) {
                                thirdTrustedContact =
                                        String.valueOf(thirdPhone);
                            }
                        }
                    }

                    if (trustedContact == null
                            || trustedContact.isEmpty()) {
                        trustedContactText.setText(
                                "Trusted contact not configured"
                        );
                    } else {
                        trustedContactText.setText(
                                "Trusted contact: "                            + trustedContact
                        );
                    }
                })
                .addOnFailureListener(error ->
                        trustedContactText.setText(
                                "Unable to load trusted contact"
                        )
                );
    }

    private void validateJourney() {
        String destination = getText(destinationInput);
        String travelTime = getText(travelTimeInput);

        if (destination.isEmpty()) {
            destinationInput.setError(
                    "Please enter your destination"
            );
            destinationInput.requestFocus();
            return;
        }

        if (travelTime.isEmpty()) {
            travelTimeInput.setError(
                    "Enter estimated time in minutes"
            );
            travelTimeInput.requestFocus();
            return;
        }

        if (trustedContact == null || trustedContact.isEmpty()) {
            Toast.makeText(
                    this,
                    "Configure a trusted contact first",
                    Toast.LENGTH_LONG
            ).show();
            return;
        }

        checkLocationPermission();
    }

    private void checkLocationPermission() {
        boolean fineLocationGranted =
                ContextCompat.checkSelfPermission(
                        this,
                        Manifest.permission.ACCESS_FINE_LOCATION
                ) == PackageManager.PERMISSION_GRANTED;

        boolean coarseLocationGranted =
                ContextCompat.checkSelfPermission(
                        this,
                        Manifest.permission.ACCESS_COARSE_LOCATION
                ) == PackageManager.PERMISSION_GRANTED;

        if (fineLocationGranted || coarseLocationGranted) {
            obtainCurrentLocation();
        } else {
            locationPermissionLauncher.launch(
                    new String[]{
                            Manifest.permission.ACCESS_FINE_LOCATION,
                            Manifest.permission.ACCESS_COARSE_LOCATION
                    }
            );
        }
    }

    private void handleLocationPermissionResult(
            Map<String, Boolean> result) {

        boolean fineGranted =
                Boolean.TRUE.equals(
                        result.get(
                                Manifest.permission.ACCESS_FINE_LOCATION
                        )
                );

        boolean coarseGranted =
                Boolean.TRUE.equals(
                        result.get(
                                Manifest.permission.ACCESS_COARSE_LOCATION
                        )
                );

        if (fineGranted || coarseGranted) {
            obtainCurrentLocation();
        } else {
            Toast.makeText(
                    this,
                    "Location permission is required"
                            + " for Safe Journey",
                    Toast.LENGTH_LONG
            ).show();
        }
    }
    @SuppressLint("MissingPermission")
    private void obtainCurrentLocation() {
        startJourneyButton.setEnabled(false);
        startJourneyButton.setText("GETTING LOCATION...");

        CancellationTokenSource tokenSource =
                new CancellationTokenSource();

        locationClient.getCurrentLocation(
                        Priority.PRIORITY_HIGH_ACCURACY,
                        tokenSource.getToken()
                )
                .addOnSuccessListener(location -> {
                    if (location != null) {
                        startJourney(location);
                    } else {
                        resetStartButton();

                        Toast.makeText(
                                this,
                                "Turn on GPS and try again",
                                Toast.LENGTH_LONG
                        ).show();
                    }
                })
                .addOnFailureListener(error -> {
                    resetStartButton();

                    Toast.makeText(
                            this,
                            "Unable to get current location",
                            Toast.LENGTH_LONG
                    ).show();
                });
    }

    private void startJourney(Location location) {
        latestKnownLocation = location;
        FirebaseUser user = firebaseAuth.getCurrentUser();

        if (user == null) {
            resetStartButton();
            Toast.makeText(
                    this,
                    "Please login again",
                    Toast.LENGTH_LONG
            ).show();
            return;
        }

        String destination = getText(destinationInput);
        String travelTime = getText(travelTimeInput);
        String formattedTravelTime = formatTravelTime(travelTime);

        double latitude = location.getLatitude();
        double longitude = location.getLongitude();

        Map<String, Object> journeyData = new HashMap<>();
        journeyData.put("userId", user.getUid());
        journeyData.put("destination", destination);
        journeyData.put("estimatedMinutes", travelTime);
        journeyData.put("trustedContact", trustedContact);
        journeyData.put("status", "active");
        journeyData.put(
                "latestLocation",
                new GeoPoint(latitude, longitude)
        );
        journeyData.put("startedAt", FieldValue.serverTimestamp());
        journeyData.put("updatedAt", FieldValue.serverTimestamp());

        currentJourneyId = firestore
                .collection("journeys")
                .document()
                .getId();

        journeyData.put(
                "trackingCode",
                currentJourneyId
        );

        List<String> guardianPhones =
                new ArrayList<>();

        if (trustedContact != null
                && !trustedContact.isEmpty()) {
            guardianPhones.add(trustedContact);
        }

        if (secondTrustedContact != null
                && !secondTrustedContact.isEmpty()) {
            guardianPhones.add(secondTrustedContact);
        }

        if (thirdTrustedContact != null
                && !thirdTrustedContact.isEmpty()) {
            guardianPhones.add(thirdTrustedContact);
        }

        journeyData.put(
                "guardianPhones",
                guardianPhones
        );

        firestore.collection("journeys")
                .document(currentJourneyId)
                .set(journeyData)
                .addOnSuccessListener(unused -> {
                    startJourneyTrackingService();
                    journeyDestinationText.setText(
                            "Travelling to " + destination
                    );

                    journeyStatusText.setText(
                            "Estimated time: " + formattedTravelTime
                                    + "\nLocation tracking active"
                                    + "\nTrusted contact: " + trustedContact
                    );

                    activeJourneySection.setVisibility(View.VISIBLE);
                    startJourneyButton.setText("JOURNEY ACTIVE");

                    Toast.makeText(
                            this,
                            "Safe Journey saved successfully",
                            Toast.LENGTH_LONG
                    ).show();
                })
                .addOnFailureListener(error -> {
                    currentJourneyId = null;
                    resetStartButton();

                    Toast.makeText(
                            this,
                            "Unable to start journey: "
                                    + error.getMessage(),
                            Toast.LENGTH_LONG
                    ).show();
                });
    }

    private void completeJourney() {
        if (currentJourneyId == null) {
            Toast.makeText(
                    this,
                    "No active journey found",
                    Toast.LENGTH_SHORT
            ).show();
            return;
        }

        Map<String, Object> updates = new HashMap<>();
        updates.put("status", "completed");
        updates.put("endedAt", FieldValue.serverTimestamp());
        updates.put("updatedAt", FieldValue.serverTimestamp());

        firestore.collection("journeys")
                .document(currentJourneyId)
                .update(updates)
                .addOnSuccessListener(unused -> {
                    stopJourneyTrackingService();
                    activeJourneySection.setVisibility(View.GONE);
                    resetStartButton();

                    destinationInput.setText("");
                    travelTimeInput.setText("");
                    currentJourneyId = null;

                    Toast.makeText(
                            this,
                            "Your journey ended safely",
                            Toast.LENGTH_LONG
                    ).show();
                })
                .addOnFailureListener(error ->
                        Toast.makeText(
                                this,
                                "Could not complete journey",
                                Toast.LENGTH_LONG
                        ).show()
                );
    }

    private void resetStartButton() {
        startJourneyButton.setEnabled(true);
        startJourneyButton.setText("START LIVE TRACKING");
    }

    private String getText(TextInputEditText input) {
        return input.getText() == null
                ? ""
                : input.getText().toString().trim();
    }
    private String formatTravelTime(String minutesText) {
        try {
            int totalMinutes = Integer.parseInt(minutesText);

            int hours = totalMinutes / 60;
            int minutes = totalMinutes % 60;

            if (hours == 0) {
                return minutes + " min";
            }

            if (minutes == 0) {
                return hours + " hr";
            }

            return hours + " hr " + minutes + " min";

        } catch (NumberFormatException exception) {
            return minutesText + " min";
        }
    }
    @SuppressLint("MissingPermission")
    private void startLiveLocationUpdates() {
        LocationRequest locationRequest =
                new LocationRequest.Builder(
                        Priority.PRIORITY_HIGH_ACCURACY,
                        10000
                )
                        .setMinUpdateIntervalMillis(5000)
                        .build();

        locationCallback = new LocationCallback() {
            @Override
            public void onLocationResult(LocationResult locationResult) {
                Location location = locationResult.getLastLocation();

                if (location != null && currentJourneyId != null) {
                    updateJourneyLocation(location);
                }
            }
        };

        locationClient.requestLocationUpdates(
                locationRequest,
                locationCallback,
                Looper.getMainLooper()
        );

        isTracking = true;
    }



    private void updateJourneyLocation(Location location) {
        Map<String, Object> updates = new HashMap<>();

        updates.put(
                "latestLocation",
                new GeoPoint(
                        location.getLatitude(),
                        location.getLongitude()
                )
        );

        updates.put("accuracy", location.getAccuracy());
        updates.put("updatedAt", FieldValue.serverTimestamp());

        firestore.collection("journeys")
                .document(currentJourneyId)
                .update(updates);
    }

    private void stopLiveLocationUpdates() {
        if (locationCallback != null && isTracking) {
            locationClient.removeLocationUpdates(locationCallback);
            isTracking = false;
        }
    }

    private void startJourneyTrackingService() {
        if (currentJourneyId == null) {
            return;
        }

        Intent serviceIntent =
                new Intent(
                        this,
                        JourneyTrackingService.class
                );

        serviceIntent.putExtra(
                JourneyTrackingService.EXTRA_JOURNEY_ID,
                currentJourneyId
        );

        ContextCompat.startForegroundService(
                this,
                serviceIntent
        );
    }

    private void stopJourneyTrackingService() {
        Intent serviceIntent =
                new Intent(
                        this,
                        JourneyTrackingService.class
                );

        stopService(serviceIntent);
    }

    private void showEmergencyOptions() {
        String[] options = {
                "Alert trusted contact",
                "Call emergency number 112"
        };

        new AlertDialog.Builder(this)
                .setTitle("Emergency SOS")
                .setMessage("Select the assistance you need")
                .setItems(options, (dialog, which) -> {
                    if (which == 0) {
                        openEmergencyMessage();
                    } else {
                        callEmergencyNumber();
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void openEmergencyMessage() {
        if (trustedContact == null || trustedContact.isEmpty()) {
            Toast.makeText(
                    this,
                    "Trusted contact is not configured",
                    Toast.LENGTH_LONG
            ).show();
            return;
        }

        String locationLink = "Location unavailable";

        if (latestKnownLocation != null) {
            locationLink =
                    "https://maps.google.com/?q="
                            + latestKnownLocation.getLatitude()
                            + ","
                            + latestKnownLocation.getLongitude();
        }

        String destination = getText(destinationInput);

        String message =
                "EMERGENCY ALERT from Safe Secure AI!\n"
                        + "I may need immediate help.\n"
                        + "Destination: " + destination + "\n"
                        + "My location: " + locationLink;

        Intent smsIntent = new Intent(Intent.ACTION_SENDTO);
        smsIntent.setData(
                Uri.parse(
                        "smsto:" + buildSmsRecipients()
                )
        );
        smsIntent.putExtra("sms_body", message);

        if (smsIntent.resolveActivity(getPackageManager()) != null) {
            startActivity(smsIntent);
        } else {
            Toast.makeText(
                    this,
                    "No messaging app found",
                    Toast.LENGTH_LONG
            ).show();
        }
    }

    private void callEmergencyNumber() {
        Intent callIntent = new Intent(
                Intent.ACTION_DIAL,
                Uri.parse("tel:112")
        );

        startActivity(callIntent);
    }

    private String buildSmsRecipients() {
        StringBuilder recipients =
                new StringBuilder(trustedContact);

        if (!secondTrustedContact.isEmpty()) {
            recipients.append(";")
                    .append(secondTrustedContact);
        }

        if (!thirdTrustedContact.isEmpty()) {
            recipients.append(";")
                    .append(thirdTrustedContact);
        }

        return recipients.toString();
    }
    private void shareTrackingCode() {
        if (currentJourneyId == null || currentJourneyId.isEmpty()) {
            Toast.makeText(
                    this,
                    "Please start a journey first",
                    Toast.LENGTH_SHORT
            ).show();
            return;
        }

        String message =
                "Track my Safe Secure AI journey.\n\n"
                        + "Tracking Code: " + currentJourneyId
                        + "\n\nOpen Safe Secure AI and select Track a Journey.";

        Intent shareIntent = new Intent(Intent.ACTION_SEND);
        shareIntent.setType("text/plain");
        shareIntent.putExtra(Intent.EXTRA_TEXT, message);

        startActivity(
                Intent.createChooser(
                        shareIntent,
                        "Share journey tracking"
                )
        );
    }


}