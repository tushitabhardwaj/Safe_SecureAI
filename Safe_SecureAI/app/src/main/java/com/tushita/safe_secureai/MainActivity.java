package com.tushita.safe_secureai;


import android.graphics.Color;
import android.location.Location;

import com.google.firebase.Timestamp;
import com.google.firebase.firestore.GeoPoint;
import com.google.firebase.firestore.QueryDocumentSnapshot;
import com.google.android.gms.location.Priority;
import com.google.android.gms.tasks.CancellationTokenSource;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.Map;

import android.content.Intent;
import android.os.Bundle;
import android.widget.TextView;
import android.widget.Toast;

import android.view.View;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.button.MaterialButton;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.Calendar;


import android.Manifest;
import android.annotation.SuppressLint;
import android.app.AlertDialog;
import android.content.pm.PackageManager;
import android.net.Uri;

import androidx.core.content.ContextCompat;

import com.google.android.gms.location.FusedLocationProviderClient;
import com.google.android.gms.location.LocationServices;

public class MainActivity extends AppCompatActivity {


    private MaterialButton liveLocationButton;

    private MaterialButton aiAssistantButton;

    private MaterialButton adminDashboardButton;

    private MaterialButton volunteerCenterButton;
    private MaterialButton crowdMonitorButton;
    private MaterialButton reportIncidentButton;

    private MaterialButton womenSafetyButton;
    private MaterialButton guardianTrackingButton;
    private String secondTrustedContact = "";
    private String thirdTrustedContact = "";
    private MaterialButton emergencyContactsButton;

    private MaterialButton sosButton;
    private FusedLocationProviderClient locationClient;
    private String trustedContact = "";
    private TextView welcomeText, roleText;
    private TextView safetyStatusText, locationStatusText;
    private MaterialButton logoutButton, trackMeButton;

    private FirebaseAuth firebaseAuth;
    private FirebaseFirestore firestore;



    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        setContentView(R.layout.activity_main);

        // Initialize Firebase
        firebaseAuth = FirebaseAuth.getInstance();
        firestore = FirebaseFirestore.getInstance();

        // Initialize dashboard buttons
        liveLocationButton = findViewById(R.id.liveLocationButton);
        aiAssistantButton = findViewById(R.id.aiAssistantButton);
        adminDashboardButton = findViewById(R.id.adminDashboardButton);
        volunteerCenterButton = findViewById(R.id.volunteerCenterButton);
        crowdMonitorButton = findViewById(R.id.crowdMonitorButton);
        reportIncidentButton = findViewById(R.id.reportIncidentButton);
        womenSafetyButton = findViewById(R.id.womenSafetyButton);
        guardianTrackingButton = findViewById(R.id.guardianTrackingButton);

        // Initialize text views
        welcomeText = findViewById(R.id.welcomeText);
        roleText = findViewById(R.id.roleText);
        safetyStatusText = findViewById(R.id.safetyStatusText);
        locationStatusText = findViewById(R.id.locationStatusText);

        // Initialize remaining buttons
        logoutButton = findViewById(R.id.logoutButton);
        trackMeButton = findViewById(R.id.trackMeButton);
        sosButton = findViewById(R.id.sosButton);
        emergencyContactsButton =
                findViewById(R.id.emergencyContactsButton);

        // Initialize location client
        locationClient =
                LocationServices.getFusedLocationProviderClient(this);

        // Check logged-in user
        FirebaseUser currentUser = firebaseAuth.getCurrentUser();

        if (currentUser == null) {
            openLoginScreen();
            return;
        }

        loadUserProfile(currentUser.getUid());

        // Logout
        logoutButton.setOnClickListener(view -> logoutUser());

        // Share Location
        liveLocationButton.setOnClickListener(
                view -> shareCurrentLocation()
        );

        aiAssistantButton.setOnClickListener(view -> {
            Intent intent = new Intent(
                    MainActivity.this,
                    AiAssistantActivity.class
            );
            startActivity(intent);
        });

        // SOS
        sosButton.setOnClickListener(
                view -> showEmergencyOptions()
        );

        // Track Me
        trackMeButton.setOnClickListener(view -> {
            Intent intent = new Intent(
                    MainActivity.this,
                    SafeJourneyActivity.class
            );
            startActivity(intent);
        });

        // Emergency Contacts
        emergencyContactsButton.setOnClickListener(view -> {
            Intent intent = new Intent(
                    MainActivity.this,
                    TrustedContactsActivity.class
            );
            startActivity(intent);
        });

        // Guardian Tracking
        guardianTrackingButton.setOnClickListener(view -> {
            Intent intent = new Intent(
                    MainActivity.this,
                    GuardianTrackingActivity.class
            );
            startActivity(intent);
        });

        // Women Safety
        womenSafetyButton.setOnClickListener(view -> {
            Intent intent = new Intent(
                    MainActivity.this,
                    WomenSafetyActivity.class
            );
            startActivity(intent);
        });

        // Report Incident
        reportIncidentButton.setOnClickListener(view -> {
            Intent intent = new Intent(
                    MainActivity.this,
                    ReportIncidentActivity.class
            );
            startActivity(intent);
        });

        // Crowd Monitor
        crowdMonitorButton.setOnClickListener(view -> {
            Intent intent = new Intent(
                    MainActivity.this,
                    CrowdMonitorActivity.class
            );
            startActivity(intent);
        });

        // Volunteer Center
        volunteerCenterButton.setOnClickListener(view -> {
            Intent intent = new Intent(
                    MainActivity.this,
                    VolunteerDashboardActivity.class
            );
            startActivity(intent);
        });

        // Admin Dashboard
        adminDashboardButton.setOnClickListener(view -> {
            Intent intent = new Intent(
                    MainActivity.this,
                    AdminDashboardActivity.class
            );
            startActivity(intent);
        });
    }


    @Override
    protected void onResume() {
        super.onResume();

        if (locationClient != null
                && safetyStatusText != null
                && locationStatusText != null) {
            updateDashboardSafetyStatus();
        }
    }

    private void loadUserProfile(String userId) {
        firestore.collection("users")
                .document(userId)
                .get()
                .addOnSuccessListener(document -> {

                    if (document.exists()) {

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

                        String name =
                                document.getString("fullName");

                        String accountType =
                                document.getString("accountType");

                        Boolean verifiedVolunteer =
                                document.getBoolean("verifiedVolunteer");

                        if (name == null
                                || name.trim().isEmpty()) {
                            name = "User";
                        }

                        welcomeText.setText(
                                getGreeting() + ", " + name
                        );

                        if ("admin".equalsIgnoreCase(accountType)) {

                            roleText.setText(
                                    "Administrator • Control access enabled"
                            );

                            adminDashboardButton.setVisibility(View.VISIBLE);
                            volunteerCenterButton.setVisibility(View.GONE);

                        } else if ("volunteer".equalsIgnoreCase(accountType)) {

                            adminDashboardButton.setVisibility(View.GONE);
                            volunteerCenterButton.setVisibility(View.VISIBLE);

                            if (Boolean.TRUE.equals(verifiedVolunteer)) {
                                roleText.setText(
                                        "Verified Volunteer • Response access enabled"
                                );
                            } else {
                                roleText.setText(
                                        "Volunteer • Verification pending"
                                );
                            }

                        } else {
                            roleText.setText(
                                    "Normal User • Secure account"
                            );

                            adminDashboardButton.setVisibility(View.GONE);
                            volunteerCenterButton.setVisibility(View.GONE);
                        }
                    }
                })
                .addOnFailureListener(error -> {
                    welcomeText.setText(getGreeting());
                    roleText.setText(
                            "Unable to load profile"
                    );

                    volunteerCenterButton.setVisibility(
                            View.GONE
                    );

                    Toast.makeText(
                            MainActivity.this,
                            "Profile loading failed",
                            Toast.LENGTH_SHORT
                    ).show();
                });
    }


    @SuppressLint("MissingPermission")
    private void updateDashboardSafetyStatus() {

        boolean locationGranted =
                ContextCompat.checkSelfPermission(
                        this,
                        Manifest.permission.ACCESS_FINE_LOCATION
                ) == PackageManager.PERMISSION_GRANTED
                        ||
                        ContextCompat.checkSelfPermission(
                                this,
                                Manifest.permission.ACCESS_COARSE_LOCATION
                        ) == PackageManager.PERMISSION_GRANTED;

        if (!locationGranted) {
            safetyStatusText.setText(
                    "Limited protection mode"
            );

            locationStatusText.setText(
                    "Allow location access for live safety updates"
            );

            return;
        }

        safetyStatusText.setText(
                "Checking your current safety status..."
        );

        locationStatusText.setText(
                "Getting your current location"
        );

        CancellationTokenSource tokenSource =
                new CancellationTokenSource();

        locationClient.getCurrentLocation(
                        Priority.PRIORITY_BALANCED_POWER_ACCURACY,
                        tokenSource.getToken()
                )
                .addOnSuccessListener(location -> {

                    if (location == null) {
                        safetyStatusText.setText(
                                "Safety monitoring is ready"
                        );

                        locationStatusText.setText(
                                "Turn on GPS for a live location update"
                        );

                        return;
                    }

                    String updateTime =
                            new SimpleDateFormat(
                                    "hh:mm a",
                                    Locale.getDefault()
                            ).format(new Date());

                    int accuracy =
                            Math.round(location.getAccuracy());

                    safetyStatusText.setText(
                            "Live safety monitoring is active"
                    );

                    locationStatusText.setText(
                            "Location verified • ±"
                                    + accuracy
                                    + " m • Updated "
                                    + updateTime
                    );

                    analyseDashboardCrowdRisk(location);
                })
                .addOnFailureListener(error -> {
                    safetyStatusText.setText(
                            "Safety monitoring is ready"
                    );

                    locationStatusText.setText(
                            "Unable to refresh location right now"
                    );
                });
    }

    private void analyseDashboardCrowdRisk(
            Location currentLocation
    ) {
        firestore.collection("crowdReports")
                .limit(100)
                .get()
                .addOnSuccessListener(querySnapshot -> {

                    long currentTime =
                            System.currentTimeMillis();

                    int totalRiskScore = 0;
                    int nearbyReportCount = 0;

                    for (QueryDocumentSnapshot document
                            : querySnapshot) {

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
                                calculateDashboardDistanceInKm(
                                        currentLocation.getLatitude(),
                                        currentLocation.getLongitude(),
                                        reportLocation.getLatitude(),
                                        reportLocation.getLongitude()
                                );

                        if (recentReport && distance <= 2.0) {
                            totalRiskScore +=
                                    riskScore.intValue();

                            nearbyReportCount++;
                        }
                    }

                    if (nearbyReportCount == 0) {
                        safetyStatusText.setText(
                                "No recent crowd warnings nearby"
                        );

                        safetyStatusText.setTextColor(
                                Color.parseColor("#7EDDD4")
                        );

                        locationStatusText.setText(
                                "Live location verified • Limited crowd data"
                        );

                        return;
                    }

                    int averageRisk =
                            totalRiskScore / nearbyReportCount;


                    String riskMessage;
                    int riskColor;

                    if (averageRisk <= 30) {
                        riskMessage = "Low crowd risk nearby";
                        riskColor = Color.parseColor("#66BB6A");

                    } else if (averageRisk <= 60) {
                        riskMessage = "Moderate crowd risk nearby";
                        riskColor = Color.parseColor("#FBC02D");

                    } else if (averageRisk <= 85) {
                        riskMessage = "High crowd risk nearby";
                        riskColor = Color.parseColor("#FB8C00");

                    } else {
                        riskMessage = "Critical crowd risk nearby";
                        riskColor = Color.parseColor("#EF5350");
                    }

                    safetyStatusText.setText(riskMessage);
                    safetyStatusText.setTextColor(riskColor);

                    locationStatusText.setText(
                            averageRisk
                                    + "/100 risk score • "
                                    + nearbyReportCount
                                    + " recent report(s) within 2 km"
                    );
                })
                .addOnFailureListener(error -> {
                    safetyStatusText.setText(
                            "Live safety monitoring is active"
                    );

                    locationStatusText.setText(
                            "Location verified • Crowd data unavailable"
                    );
                });
    }

    private double calculateDashboardDistanceInKm(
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

    private String getGreeting() {
        int hour = Calendar.getInstance()
                .get(Calendar.HOUR_OF_DAY);

        if (hour < 12) {
            return "Good morning";
        } else if (hour < 17) {
            return "Good afternoon";
        } else {
            return "Good evening";
        }
    }

    private void logoutUser() {
        firebaseAuth.signOut();
        openLoginScreen();
    }

    private void openLoginScreen() {
        Intent intent =
                new Intent(MainActivity.this, LoginActivity.class);

        intent.setFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK |
                        Intent.FLAG_ACTIVITY_CLEAR_TASK
        );

        startActivity(intent);
        finish();
    }

    private void showEmergencyOptions() {
        String[] options = {
                "Alert trusted contact",
                "Call emergency number 112"
        };

        new AlertDialog.Builder(this)
                .setTitle("Emergency SOS")
                .setItems(options, (dialog, which) -> {
                    if (which == 0) {
                        getLocationAndOpenMessage();
                    } else {
                        Intent intent = new Intent(
                                Intent.ACTION_DIAL,
                                Uri.parse("tel:112")
                        );
                        startActivity(intent);
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    @SuppressLint("MissingPermission")
    private void getLocationAndOpenMessage() {
        if (trustedContact == null || trustedContact.isEmpty()) {
            Toast.makeText(
                    this,
                    "Trusted contact is not configured",
                    Toast.LENGTH_LONG
            ).show();
            return;
        }

        boolean locationGranted =
                ContextCompat.checkSelfPermission(
                        this,
                        Manifest.permission.ACCESS_FINE_LOCATION
                ) == PackageManager.PERMISSION_GRANTED
                        ||
                        ContextCompat.checkSelfPermission(
                                this,
                                Manifest.permission.ACCESS_COARSE_LOCATION
                        ) == PackageManager.PERMISSION_GRANTED;

        if (!locationGranted) {
            Toast.makeText(
                    this,
                    "Please allow location permission",
                    Toast.LENGTH_LONG
            ).show();
            return;
        }

        locationClient.getLastLocation()
                .addOnSuccessListener(location -> {
                    String locationLink = "Location unavailable";

                    if (location != null) {
                        locationLink =
                                "https://maps.google.com/?q="
                                        + location.getLatitude()
                                        + ","
                                        + location.getLongitude();
                    }

                    String message =
                            "EMERGENCY ALERT from Safe Secure AI!\n"
                                    + "I may need immediate help.\n"
                                    + "My location: " + locationLink;

                    Intent smsIntent =
                            new Intent(Intent.ACTION_SENDTO);

                    smsIntent.setData(
                            Uri.parse(
                                    "smsto:" + buildSmsRecipients()
                            )
                    );

                    smsIntent.putExtra("sms_body", message);
                    startActivity(smsIntent);
                });
    }


    private String buildSmsRecipients() {
        StringBuilder recipients =
                new StringBuilder(trustedContact);

        if (secondTrustedContact != null
                && !secondTrustedContact.isEmpty()) {
            recipients.append(";")
                    .append(secondTrustedContact);
        }

        if (thirdTrustedContact != null
                && !thirdTrustedContact.isEmpty()) {
            recipients.append(";")
                    .append(thirdTrustedContact);
        }

        return recipients.toString();
    }

    private static final int LOCATION_PERMISSION_REQUEST = 1001;

    private boolean hasLocationPermission() {
        return ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
                || ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED;
    }

    private void shareCurrentLocation() {

        if (!hasLocationPermission()) {
            requestPermissions(
                    new String[]{
                            Manifest.permission.ACCESS_FINE_LOCATION,
                            Manifest.permission.ACCESS_COARSE_LOCATION
                    },
                    LOCATION_PERMISSION_REQUEST
            );
            return;
        }

        Toast.makeText(
                this,
                "Getting your current location...",
                Toast.LENGTH_SHORT
        ).show();

        CancellationTokenSource tokenSource =
                new CancellationTokenSource();

        locationClient.getCurrentLocation(
                Priority.PRIORITY_HIGH_ACCURACY,
                tokenSource.getToken()
        ).addOnSuccessListener(location -> {

            if (location != null) {
                sendLocationToApps(location);
            } else {
                getLastKnownLocation();
            }

        }).addOnFailureListener(error -> {
            getLastKnownLocation();
        });
    }

    @SuppressLint("MissingPermission")
    private void getLastKnownLocation() {

        if (!hasLocationPermission()) {
            Toast.makeText(
                    this,
                    "Location permission is required",
                    Toast.LENGTH_LONG
            ).show();
            return;
        }

        locationClient.getLastLocation()
                .addOnSuccessListener(location -> {

                    if (location != null) {
                        sendLocationToApps(location);
                    } else {
                        Toast.makeText(
                                this,
                                "Unable to get location. Please turn on GPS and try again.",
                                Toast.LENGTH_LONG
                        ).show();
                    }

                })
                .addOnFailureListener(error ->
                        Toast.makeText(
                                this,
                                "Location failed: " + error.getMessage(),
                                Toast.LENGTH_LONG
                        ).show()
                );
    }

    private void sendLocationToApps(Location location) {

        double latitude = location.getLatitude();
        double longitude = location.getLongitude();

        String mapLink = "https://www.google.com/maps/search/?api=1&query="
                + latitude + "," + longitude;

        String message =
                "My current location shared through Safe Secure AI:\n"
                        + mapLink;

        Intent shareIntent = new Intent(Intent.ACTION_SEND);
        shareIntent.setType("text/plain");
        shareIntent.putExtra(Intent.EXTRA_TEXT, message);

        startActivity(
                Intent.createChooser(
                        shareIntent,
                        "Share your current location"
                )
        );
    }

    @Override
    public void onRequestPermissionsResult(
            int requestCode,
            String[] permissions,
            int[] grantResults
    ) {
        super.onRequestPermissionsResult(
                requestCode,
                permissions,
                grantResults
        );

        if (requestCode == LOCATION_PERMISSION_REQUEST) {

            if (hasLocationPermission()) {
                shareCurrentLocation();
            } else {
                Toast.makeText(
                        this,
                        "Location permission denied. Please allow it to share your location.",
                        Toast.LENGTH_LONG
                ).show();
            }
        }
    }
}