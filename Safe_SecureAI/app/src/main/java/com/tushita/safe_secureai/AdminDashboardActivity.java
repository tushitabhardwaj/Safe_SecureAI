package com.tushita.safe_secureai;

import android.os.Bundle;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QueryDocumentSnapshot;

import java.util.HashMap;
import java.util.Map;
import android.content.Intent;

public class AdminDashboardActivity extends AppCompatActivity {



    private MaterialButton manageIncidentsButton;

    private MaterialButton aiSurveillanceButton;
    private TextView adminBackButton;
    private TextView adminAccessStatusText;
    private TextView adminAccessInfoText;
    private TextView noPendingVolunteerText;
    private TextView pendingVolunteerNameText;
    private TextView pendingVolunteerEmailText;
    private TextView pendingVolunteerPhoneText;
    private TextView pendingVolunteerUidText;

    private MaterialButton loadPendingVolunteerButton;
    private MaterialButton approveVolunteerButton;
    private MaterialButton rejectVolunteerButton;
    private MaterialCardView volunteerReviewCard;

    private FirebaseFirestore firestore;
    private FirebaseUser currentUser;

    private String selectedVolunteerId;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_admin_dashboard);

        firestore = FirebaseFirestore.getInstance();
        currentUser = FirebaseAuth.getInstance().getCurrentUser();

        manageIncidentsButton =
                findViewById(R.id.manageIncidentsButton);

        aiSurveillanceButton =
                findViewById(R.id.aiSurveillanceButton);

        adminBackButton = findViewById(R.id.adminBackButton);
        adminAccessStatusText =
                findViewById(R.id.adminAccessStatusText);
        adminAccessInfoText =
                findViewById(R.id.adminAccessInfoText);
        noPendingVolunteerText =
                findViewById(R.id.noPendingVolunteerText);

        pendingVolunteerNameText =
                findViewById(R.id.pendingVolunteerNameText);
        pendingVolunteerEmailText =
                findViewById(R.id.pendingVolunteerEmailText);
        pendingVolunteerPhoneText =
                findViewById(R.id.pendingVolunteerPhoneText);
        pendingVolunteerUidText =
                findViewById(R.id.pendingVolunteerUidText);

        loadPendingVolunteerButton =
                findViewById(R.id.loadPendingVolunteerButton);
        approveVolunteerButton =
                findViewById(R.id.approveVolunteerButton);
        rejectVolunteerButton =
                findViewById(R.id.rejectVolunteerButton);
        volunteerReviewCard =
                findViewById(R.id.volunteerReviewCard);

        adminBackButton.setOnClickListener(view -> finish());

        loadPendingVolunteerButton.setOnClickListener(
                view -> loadPendingVolunteer()
        );

        approveVolunteerButton.setOnClickListener(
                view -> updateVolunteerStatus(true)
        );

        rejectVolunteerButton.setOnClickListener(
                view -> updateVolunteerStatus(false)
        );

        verifyAdminAccess();


        manageIncidentsButton.setOnClickListener(view -> {
            Intent intent = new Intent(
                    AdminDashboardActivity.this,
                    AdminIncidentActivity.class
            );
            startActivity(intent);
        });

        aiSurveillanceButton.setOnClickListener(view -> {
            Intent intent = new Intent(
                    AdminDashboardActivity.this,
                    AiSurveillanceActivity.class
            );
            startActivity(intent);
        });
    }

    private void verifyAdminAccess() {
        if (currentUser == null) {
            showAccessDenied("Please login first");
            return;
        }

        firestore.collection("users")
                .document(currentUser.getUid())
                .get()
                .addOnSuccessListener(document -> {
                    String accountType =
                            document.getString("accountType");

                    if ("admin".equalsIgnoreCase(accountType)) {
                        adminAccessStatusText.setText(
                                "Administrator access verified"
                        );

                        adminAccessStatusText.setTextColor(
                                getColor(
                                        android.R.color.holo_green_dark
                                )
                        );

                        adminAccessInfoText.setText(
                                "You can review pending volunteer applications."
                        );

                        loadPendingVolunteerButton.setEnabled(true);
                        manageIncidentsButton.setEnabled(true);
                        aiSurveillanceButton.setEnabled(true);

                    } else {
                        showAccessDenied(

                                "This account is not an administrator"

                        );
                    }
                })
                .addOnFailureListener(error ->
                        showAccessDenied(
                                "Unable to verify administrator access"
                        )
                );
    }

    private void showAccessDenied(String message) {
        adminAccessStatusText.setText("Access denied");
        adminAccessInfoText.setText(message);
        loadPendingVolunteerButton.setEnabled(false);
        manageIncidentsButton.setEnabled(false);
        aiSurveillanceButton.setEnabled(false);
        volunteerReviewCard.setVisibility(View.GONE);
    }

    private void loadPendingVolunteer() {
        loadPendingVolunteerButton.setEnabled(false);
        loadPendingVolunteerButton.setText("LOADING...");

        firestore.collection("users")
                .limit(100)
                .get()
                .addOnSuccessListener(querySnapshot -> {
                    QueryDocumentSnapshot pendingVolunteer = null;

                    for (QueryDocumentSnapshot document :
                            querySnapshot) {

                        String accountType =
                                document.getString("accountType");

                        Boolean verified =
                                document.getBoolean(
                                        "verifiedVolunteer"
                                );

                        String reviewStatus =
                                document.getString(
                                        "volunteerReviewStatus"
                                );

                        boolean isVolunteer =
                                "volunteer".equalsIgnoreCase(
                                        accountType
                                );

                        boolean isPending =
                                !Boolean.TRUE.equals(verified)
                                        && !"rejected".equalsIgnoreCase(
                                        reviewStatus
                                );

                        if (isVolunteer && isPending) {
                            pendingVolunteer = document;
                            break;
                        }
                    }

                    resetLoadButton();

                    if (pendingVolunteer == null) {
                        selectedVolunteerId = null;
                        volunteerReviewCard.setVisibility(View.GONE);
                        noPendingVolunteerText.setVisibility(View.VISIBLE);
                        noPendingVolunteerText.setText(
                                "No pending volunteer applications"
                        );
                        return;
                    }

                    displayVolunteer(pendingVolunteer);
                })
                .addOnFailureListener(error -> {
                    resetLoadButton();

                    Toast.makeText(
                            this,
                            "Unable to load volunteers: "
                                    + error.getMessage(),
                            Toast.LENGTH_LONG
                    ).show();
                });
    }

    private void displayVolunteer(
            QueryDocumentSnapshot document
    ) {
        selectedVolunteerId = document.getId();

        String name = document.getString("fullName");
        String email = document.getString("email");
        String phone = document.getString("phone");

        if (name == null || name.trim().isEmpty()) {
            name = "Not provided";
        }

        if (email == null || email.trim().isEmpty()) {
            email = "Not provided";
        }

        if (phone == null || phone.trim().isEmpty()) {
            phone = "Not provided";
        }

        pendingVolunteerNameText.setText(
                "Name: " + name
        );

        pendingVolunteerEmailText.setText(
                "Email: " + email
        );

        pendingVolunteerPhoneText.setText(
                "Phone: " + phone
        );

        pendingVolunteerUidText.setText(
                "User ID: " + selectedVolunteerId
        );

        noPendingVolunteerText.setVisibility(View.GONE);
        volunteerReviewCard.setVisibility(View.VISIBLE);

        approveVolunteerButton.setEnabled(true);
        rejectVolunteerButton.setEnabled(true);
    }

    private void updateVolunteerStatus(boolean approved) {
        if (selectedVolunteerId == null
                || currentUser == null) {
            return;
        }

        approveVolunteerButton.setEnabled(false);
        rejectVolunteerButton.setEnabled(false);

        Map<String, Object> updates = new HashMap<>();

        updates.put("verifiedVolunteer", approved);
        updates.put(
                "volunteerReviewStatus",
                approved ? "approved" : "rejected"
        );

        updates.put(
                approved ? "verifiedAt" : "rejectedAt",
                FieldValue.serverTimestamp()
        );

        updates.put(
                "reviewedByAdmin",
                currentUser.getUid()
        );

        firestore.collection("users")
                .document(selectedVolunteerId)
                .update(updates)
                .addOnSuccessListener(unused -> {
                    Toast.makeText(
                            this,
                            approved
                                    ? "Volunteer approved"
                                    : "Volunteer rejected",
                            Toast.LENGTH_LONG
                    ).show();

                    selectedVolunteerId = null;
                    volunteerReviewCard.setVisibility(View.GONE);
                    noPendingVolunteerText.setVisibility(View.VISIBLE);
                    noPendingVolunteerText.setText(
                            "Load the next pending volunteer"
                    );

                    loadPendingVolunteerButton.setEnabled(true);
                })
                .addOnFailureListener(error -> {
                    approveVolunteerButton.setEnabled(true);
                    rejectVolunteerButton.setEnabled(true);

                    Toast.makeText(
                            this,
                            "Update failed: "
                                    + error.getMessage(),
                            Toast.LENGTH_LONG
                    ).show();
                });
    }

    private void resetLoadButton() {
        loadPendingVolunteerButton.setEnabled(true);
        loadPendingVolunteerButton.setText(
                "LOAD PENDING VOLUNTEER"
        );
    }
}