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
import com.google.firebase.Timestamp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.GeoPoint;
import com.google.firebase.firestore.QueryDocumentSnapshot;

import java.text.SimpleDateFormat;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

public class AdminIncidentActivity extends AppCompatActivity {

    private TextView adminIncidentBackButton;
    private TextView noAdminIncidentText;
    private TextView adminIncidentCategoryText;
    private TextView adminIncidentDescriptionText;
    private TextView adminIncidentStatusText;
    private TextView adminIncidentReporterText;
    private TextView adminIncidentTimeText;

    private MaterialButton loadAdminIncidentButton;
    private MaterialButton adminOpenMapButton;
    private MaterialButton dismissIncidentButton;
    private MaterialButton resolveIncidentButton;
    private MaterialCardView adminIncidentCard;

    private FirebaseFirestore firestore;
    private FirebaseUser currentUser;

    private String selectedIncidentId;
    private GeoPoint selectedIncidentLocation;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_admin_incident);

        firestore = FirebaseFirestore.getInstance();
        currentUser = FirebaseAuth.getInstance().getCurrentUser();

        adminIncidentBackButton =
                findViewById(R.id.adminIncidentBackButton);
        noAdminIncidentText =
                findViewById(R.id.noAdminIncidentText);
        adminIncidentCategoryText =
                findViewById(R.id.adminIncidentCategoryText);
        adminIncidentDescriptionText =
                findViewById(R.id.adminIncidentDescriptionText);
        adminIncidentStatusText =
                findViewById(R.id.adminIncidentStatusText);
        adminIncidentReporterText =
                findViewById(R.id.adminIncidentReporterText);
        adminIncidentTimeText =
                findViewById(R.id.adminIncidentTimeText);

        loadAdminIncidentButton =
                findViewById(R.id.loadAdminIncidentButton);
        adminOpenMapButton =
                findViewById(R.id.adminOpenMapButton);
        dismissIncidentButton =
                findViewById(R.id.dismissIncidentButton);
        resolveIncidentButton =
                findViewById(R.id.resolveIncidentButton);
        adminIncidentCard =
                findViewById(R.id.adminIncidentCard);

        loadAdminIncidentButton.setEnabled(false);

        adminIncidentBackButton.setOnClickListener(
                view -> finish()
        );

        loadAdminIncidentButton.setOnClickListener(
                view -> loadActiveIncident()
        );

        adminOpenMapButton.setOnClickListener(
                view -> openIncidentLocation()
        );

        resolveIncidentButton.setOnClickListener(
                view -> closeIncident("resolved")
        );

        dismissIncidentButton.setOnClickListener(
                view -> closeIncident("dismissed")
        );

        verifyAdminAccess();
    }

    private void verifyAdminAccess() {
        if (currentUser == null) {
            showAccessDenied();
            return;
        }

        firestore.collection("users")
                .document(currentUser.getUid())
                .get()
                .addOnSuccessListener(document -> {
                    String accountType =
                            document.getString("accountType");

                    if ("admin".equalsIgnoreCase(accountType)) {
                        loadAdminIncidentButton.setEnabled(true);
                    } else {
                        showAccessDenied();
                    }
                })
                .addOnFailureListener(error ->
                        showAccessDenied()
                );
    }

    private void showAccessDenied() {
        loadAdminIncidentButton.setEnabled(false);
        noAdminIncidentText.setText(
                "Administrator access required"
        );

        Toast.makeText(
                this,
                "Access denied",
                Toast.LENGTH_LONG
        ).show();
    }

    private void loadActiveIncident() {
        loadAdminIncidentButton.setEnabled(false);
        loadAdminIncidentButton.setText("LOADING...");

        firestore.collection("incidentReports")
                .limit(100)
                .get()
                .addOnSuccessListener(querySnapshot -> {
                    QueryDocumentSnapshot selectedIncident = null;

                    for (QueryDocumentSnapshot document :
                            querySnapshot) {

                        String status =
                                document.getString("status");

                        if (status == null
                                || "pending".equalsIgnoreCase(status)
                                || "accepted".equalsIgnoreCase(status)) {
                            selectedIncident = document;
                            break;
                        }
                    }

                    resetLoadButton();

                    if (selectedIncident == null) {
                        selectedIncidentId = null;
                        selectedIncidentLocation = null;

                        adminIncidentCard.setVisibility(View.GONE);
                        noAdminIncidentText.setVisibility(View.VISIBLE);
                        noAdminIncidentText.setText(
                                "No active incident reports"
                        );
                        return;
                    }

                    displayIncident(selectedIncident);
                })
                .addOnFailureListener(error -> {
                    resetLoadButton();

                    Toast.makeText(
                            this,
                            "Unable to load reports: "
                                    + error.getMessage(),
                            Toast.LENGTH_LONG
                    ).show();
                });
    }

    private void displayIncident(
            QueryDocumentSnapshot document
    ) {
        selectedIncidentId = document.getId();
        selectedIncidentLocation =
                document.getGeoPoint("location");

        String category = document.getString("category");
        String description =
                document.getString("description");
        String status = document.getString("status");
        String reporterEmail =
                document.getString("reporterEmail");

        Boolean anonymous =
                document.getBoolean("anonymous");

        Timestamp reportedAt =
                document.getTimestamp("reportedAt");

        if (category == null) {
            category = "Safety incident";
        }

        if (description == null) {
            description = "No description available";
        }

        if (status == null) {
            status = "pending";
        }

        adminIncidentCategoryText.setText(category);
        adminIncidentDescriptionText.setText(description);

        adminIncidentStatusText.setText(
                "Status: " + status.toUpperCase(Locale.getDefault())
        );

        if (Boolean.TRUE.equals(anonymous)) {
            adminIncidentReporterText.setText(
                    "Reporter: Anonymous"
            );
        } else {
            adminIncidentReporterText.setText(
                    "Reporter: "
                            + (reporterEmail == null
                            ? "Unavailable"
                            : reporterEmail)
            );
        }

        if (reportedAt != null) {
            SimpleDateFormat formatter =
                    new SimpleDateFormat(
                            "dd MMM yyyy, hh:mm a",
                            Locale.getDefault()
                    );

            adminIncidentTimeText.setText(
                    "Reported: "
                            + formatter.format(
                            reportedAt.toDate()
                    )
            );
        } else {
            adminIncidentTimeText.setText(
                    "Reported: Time unavailable"
            );
        }

        adminOpenMapButton.setEnabled(
                selectedIncidentLocation != null
        );

        resolveIncidentButton.setEnabled(true);
        dismissIncidentButton.setEnabled(true);

        noAdminIncidentText.setVisibility(View.GONE);
        adminIncidentCard.setVisibility(View.VISIBLE);
    }

    private void openIncidentLocation() {
        if (selectedIncidentLocation == null) {
            Toast.makeText(
                    this,
                    "Location unavailable",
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

    private void closeIncident(String newStatus) {
        if (selectedIncidentId == null
                || currentUser == null) {
            return;
        }

        resolveIncidentButton.setEnabled(false);
        dismissIncidentButton.setEnabled(false);

        Map<String, Object> updates = new HashMap<>();

        updates.put("status", newStatus);
        updates.put(
                "reviewedByAdmin",
                currentUser.getUid()
        );
        updates.put(
                "closedAt",
                FieldValue.serverTimestamp()
        );

        firestore.collection("incidentReports")
                .document(selectedIncidentId)
                .update(updates)
                .addOnSuccessListener(unused -> {
                    Toast.makeText(
                            this,
                            "Incident marked as " + newStatus,
                            Toast.LENGTH_LONG
                    ).show();

                    selectedIncidentId = null;
                    selectedIncidentLocation = null;

                    adminIncidentCard.setVisibility(View.GONE);
                    noAdminIncidentText.setVisibility(View.VISIBLE);
                    noAdminIncidentText.setText(
                            "Load the next active incident"
                    );
                })
                .addOnFailureListener(error -> {
                    resolveIncidentButton.setEnabled(true);
                    dismissIncidentButton.setEnabled(true);

                    Toast.makeText(
                            this,
                            "Update failed: "
                                    + error.getMessage(),
                            Toast.LENGTH_LONG
                    ).show();
                });
    }

    private void resetLoadButton() {
        loadAdminIncidentButton.setEnabled(true);
        loadAdminIncidentButton.setText(
                "LOAD ACTIVE INCIDENT"
        );
    }
}