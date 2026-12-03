package com.tushita.safe_secureai;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.textfield.TextInputEditText;
import com.google.firebase.Timestamp;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.GeoPoint;
import com.google.firebase.firestore.ListenerRegistration;

import java.text.SimpleDateFormat;
import java.util.Locale;

public class GuardianTrackingActivity extends AppCompatActivity {

    private TextInputEditText trackingCodeInput;
    private MaterialButton startTrackingButton;
    private MaterialButton openMapButton;
    private MaterialCardView journeyDetailsCard;
    private TextView guardianBackButton;
    private TextView trackingStatusText;
    private TextView trackingDestinationText;
    private TextView trackingUpdatedText;

    private FirebaseFirestore firestore;
    private ListenerRegistration journeyListener;

    private double latestLatitude;
    private double latestLongitude;
    private boolean locationAvailable = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_guardian_tracking);

        firestore = FirebaseFirestore.getInstance();

        trackingCodeInput = findViewById(R.id.trackingCodeInput);
        startTrackingButton = findViewById(R.id.startTrackingButton);
        openMapButton = findViewById(R.id.openMapButton);
        journeyDetailsCard = findViewById(R.id.journeyDetailsCard);
        guardianBackButton = findViewById(R.id.guardianBackButton);
        trackingStatusText = findViewById(R.id.trackingStatusText);
        trackingDestinationText =
                findViewById(R.id.trackingDestinationText);
        trackingUpdatedText = findViewById(R.id.trackingUpdatedText);

        guardianBackButton.setOnClickListener(view -> finish());

        startTrackingButton.setOnClickListener(view -> {
            String trackingCode = trackingCodeInput.getText() == null
                    ? ""
                    : trackingCodeInput.getText().toString().trim();

            if (trackingCode.isEmpty()) {
                trackingCodeInput.setError("Enter tracking code");
                return;
            }

            startLiveTracking(trackingCode);
        });

        openMapButton.setOnClickListener(view -> openLiveLocation());
    }

    private void startLiveTracking(String trackingCode) {
        if (journeyListener != null) {
            journeyListener.remove();
        }

        startTrackingButton.setEnabled(false);
        startTrackingButton.setText("CONNECTING...");

        journeyListener = firestore.collection("journeys")
                .document(trackingCode)
                .addSnapshotListener((document, error) -> {

                    startTrackingButton.setEnabled(true);
                    startTrackingButton.setText("START LIVE TRACKING");

                    if (error != null) {
                        journeyDetailsCard.setVisibility(View.GONE);

                        Toast.makeText(
                                this,
                                "Unable to access journey. Check the code "
                                        + "and registered phone number.",
                                Toast.LENGTH_LONG
                        ).show();
                        return;
                    }

                    if (document == null || !document.exists()) {
                        journeyDetailsCard.setVisibility(View.GONE);

                        Toast.makeText(
                                this,
                                "Journey not found",
                                Toast.LENGTH_SHORT
                        ).show();
                        return;
                    }

                    showJourneyDetails(document);
                });
    }

    private void showJourneyDetails(DocumentSnapshot document) {
        journeyDetailsCard.setVisibility(View.VISIBLE);

        String status = document.getString("status");
        String destination = document.getString("destination");

        if (status == null) {
            status = "Unknown";
        }

        if (destination == null || destination.trim().isEmpty()) {
            destination = "Not provided";
        }

        if ("active".equalsIgnoreCase(status)) {
            trackingStatusText.setText("● Journey Active");
            trackingStatusText.setTextColor(
                    getColor(android.R.color.holo_green_dark)
            );
        } else if ("completed".equalsIgnoreCase(status)) {
            trackingStatusText.setText("✓ Reached Safely");
            trackingStatusText.setTextColor(
                    getColor(android.R.color.holo_blue_dark)
            );
        } else {
            trackingStatusText.setText("Status: " + status);
        }

        trackingDestinationText.setText(
                "Destination: " + destination
        );

        Timestamp updatedAt = document.getTimestamp("updatedAt");

        if (updatedAt != null) {
            SimpleDateFormat formatter = new SimpleDateFormat(
                    "dd MMM yyyy, hh:mm a",
                    Locale.getDefault()
            );

            trackingUpdatedText.setText(
                    "Last updated: "
                            + formatter.format(updatedAt.toDate())
            );
        } else {
            trackingUpdatedText.setText("Last updated: unavailable");
        }

        GeoPoint latestLocation =
                document.getGeoPoint("latestLocation");

        if (latestLocation != null) {
            latestLatitude = latestLocation.getLatitude();
            latestLongitude = latestLocation.getLongitude();
            locationAvailable = true;
            openMapButton.setEnabled(true);
        } else {
            locationAvailable = false;
            openMapButton.setEnabled(false);
        }
    }

    private void openLiveLocation() {
        if (!locationAvailable) {
            Toast.makeText(
                    this,
                    "Live location is not available yet",
                    Toast.LENGTH_SHORT
            ).show();
            return;
        }

        Uri mapUri = Uri.parse(
                "https://maps.google.com/?q="
                        + latestLatitude
                        + ","
                        + latestLongitude
        );

        Intent mapIntent = new Intent(Intent.ACTION_VIEW, mapUri);
        startActivity(mapIntent);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();

        if (journeyListener != null) {
            journeyListener.remove();
        }
    }
}