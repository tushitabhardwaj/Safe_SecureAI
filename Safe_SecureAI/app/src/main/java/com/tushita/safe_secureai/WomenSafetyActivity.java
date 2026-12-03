package com.tushita.safe_secureai;

import android.Manifest;
import android.annotation.SuppressLint;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.media.MediaPlayer;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.Bundle;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.google.android.gms.location.FusedLocationProviderClient;
import com.google.android.gms.location.LocationServices;
import com.google.android.material.button.MaterialButton;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.Map;


public class WomenSafetyActivity extends AppCompatActivity {

    private TextView womenSafetyBackButton;
    private MaterialButton womenQuickSosButton;
    private MaterialButton sirenButton;
    private MaterialButton fakeCallButton;
    private MaterialButton womenSafeJourneyButton;
    private MaterialButton call112Button;

    private FirebaseFirestore firestore;
    private FusedLocationProviderClient locationClient;

    private String primaryContact = "";
    private String secondContact = "";
    private String thirdContact = "";

    private MediaPlayer sirenPlayer;
    private boolean sirenPlaying = false;

    private final ActivityResultLauncher<String[]> locationPermissionLauncher =
            registerForActivityResult(
                    new ActivityResultContracts.RequestMultiplePermissions(),
                    result -> {
                        Boolean fineGranted =
                                result.get(Manifest.permission.ACCESS_FINE_LOCATION);

                        Boolean coarseGranted =
                                result.get(Manifest.permission.ACCESS_COARSE_LOCATION);

                        if (Boolean.TRUE.equals(fineGranted)
                                || Boolean.TRUE.equals(coarseGranted)) {
                            sendQuickSos();
                        } else {
                            openSosMessage("Location permission was not granted.");
                        }
                    }
            );

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_women_safety);

        findViewById(R.id.shakeSosButton).setOnClickListener(view -> {
            Intent intent = new Intent(
                    this,
                    ShakeSosActivity.class
            );
            startActivity(intent);
        });

        findViewById(R.id.evidenceButton).setOnClickListener(view -> {
            Intent intent = new Intent(
                    this,
                    EvidenceActivity.class
            );
            startActivity(intent);
        });

        firestore = FirebaseFirestore.getInstance();
        locationClient =
                LocationServices.getFusedLocationProviderClient(this);

        womenSafetyBackButton =
                findViewById(R.id.womenSafetyBackButton);
        womenQuickSosButton =
                findViewById(R.id.womenQuickSosButton);
        sirenButton = findViewById(R.id.sirenButton);
        fakeCallButton = findViewById(R.id.fakeCallButton);
        womenSafeJourneyButton =
                findViewById(R.id.womenSafeJourneyButton);
        call112Button = findViewById(R.id.call112Button);

        loadTrustedContacts();

        womenSafetyBackButton.setOnClickListener(view -> finish());

        womenQuickSosButton.setOnClickListener(view ->
                checkLocationAndSendSos()
        );

        sirenButton.setOnClickListener(view -> toggleSiren());

        womenSafeJourneyButton.setOnClickListener(view -> {
            Intent intent = new Intent(
                    WomenSafetyActivity.this,
                    SafeJourneyActivity.class
            );
            startActivity(intent);
        });

        call112Button.setOnClickListener(view -> {
            Intent intent = new Intent(
                    Intent.ACTION_DIAL,
                    Uri.parse("tel:112")
            );
            startActivity(intent);
        });

        fakeCallButton.setOnClickListener(view -> {
            Intent intent = new Intent(
                    WomenSafetyActivity.this,
                    FakeCallActivity.class
            );
            startActivity(intent);
        });
    }

    private void loadTrustedContacts() {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();

        if (user == null) {
            return;
        }

        firestore.collection("users")
                .document(user.getUid())
                .get()
                .addOnSuccessListener(document -> {
                    String oldEmergencyContact =
                            document.getString("emergencyContact");

                    if (oldEmergencyContact != null) {
                        primaryContact = oldEmergencyContact.trim();
                    }

                    Map<String, Object> contacts =
                            (Map<String, Object>)
                                    document.get("trustedContacts");

                    if (contacts != null) {
                        primaryContact = getContact(
                                contacts,
                                "primaryPhone",
                                primaryContact
                        );

                        secondContact = getContact(
                                contacts,
                                "secondPhone",
                                ""
                        );

                        thirdContact = getContact(
                                contacts,
                                "thirdPhone",
                                ""
                        );
                    }
                });
    }

    private String getContact(
            Map<String, Object> contacts,
            String key,
            String defaultValue
    ) {
        Object value = contacts.get(key);

        if (value == null) {
            return defaultValue;
        }

        return value.toString().trim();
    }

    private void checkLocationAndSendSos() {
        if (buildRecipients().isEmpty()) {
            Toast.makeText(
                    this,
                    "Please add a trusted contact first",
                    Toast.LENGTH_LONG
            ).show();
            return;
        }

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
            sendQuickSos();
        } else {
            locationPermissionLauncher.launch(
                    new String[]{
                            Manifest.permission.ACCESS_FINE_LOCATION,
                            Manifest.permission.ACCESS_COARSE_LOCATION
                    }
            );
        }
    }

    @SuppressLint("MissingPermission")
    private void sendQuickSos() {
        womenQuickSosButton.setEnabled(false);
        womenQuickSosButton.setText("GETTING LOCATION...");

        locationClient.getLastLocation()
                .addOnSuccessListener(location -> {
                    womenQuickSosButton.setEnabled(true);
                    womenQuickSosButton.setText("QUICK SOS");

                    if (location != null) {
                        String locationLink =
                                "https://maps.google.com/?q="
                                        + location.getLatitude()
                                        + ","
                                        + location.getLongitude();

                        openSosMessage(locationLink);
                    } else {
                        openSosMessage("Current location unavailable.");
                    }
                })
                .addOnFailureListener(error -> {
                    womenQuickSosButton.setEnabled(true);
                    womenQuickSosButton.setText("QUICK SOS");
                    openSosMessage("Current location unavailable.");
                });
    }

    private void openSosMessage(String locationInformation) {
        String recipients = buildRecipients();

        if (recipients.isEmpty()) {
            Toast.makeText(
                    this,
                    "Trusted contact is unavailable",
                    Toast.LENGTH_LONG
            ).show();
            return;
        }

        String message =
                "EMERGENCY ALERT from Safe Secure AI!\n"
                        + "I may need immediate help.\n"
                        + "My location: "
                        + locationInformation;

        Intent smsIntent = new Intent(Intent.ACTION_SENDTO);
        smsIntent.setData(
                Uri.parse("smsto:" + recipients)
        );
        smsIntent.putExtra("sms_body", message);

        startActivity(smsIntent);
    }

    private String buildRecipients() {
        StringBuilder recipients = new StringBuilder();

        addRecipient(recipients, primaryContact);
        addRecipient(recipients, secondContact);
        addRecipient(recipients, thirdContact);

        return recipients.toString();
    }

    private void addRecipient(
            StringBuilder recipients,
            String contact
    ) {
        if (contact == null || contact.trim().isEmpty()) {
            return;
        }

        if (recipients.length() > 0) {
            recipients.append(";");
        }

        recipients.append(contact.trim());
    }

    private void toggleSiren() {
        if (sirenPlaying) {
            stopSiren();
            return;
        }

        Uri alarmSound = RingtoneManager.getDefaultUri(
                RingtoneManager.TYPE_ALARM
        );

        if (alarmSound == null) {
            alarmSound = RingtoneManager.getDefaultUri(
                    RingtoneManager.TYPE_NOTIFICATION
            );
        }

        sirenPlayer = MediaPlayer.create(this, alarmSound);

        if (sirenPlayer == null) {
            Toast.makeText(
                    this,
                    "Emergency sound is unavailable",
                    Toast.LENGTH_SHORT
            ).show();
            return;
        }

        sirenPlayer.setLooping(true);
        sirenPlayer.start();
        sirenPlaying = true;
        sirenButton.setText("STOP EMERGENCY SIREN");
    }

    private void stopSiren() {
        if (sirenPlayer != null) {
            if (sirenPlayer.isPlaying()) {
                sirenPlayer.stop();
            }

            sirenPlayer.release();
            sirenPlayer = null;
        }

        sirenPlaying = false;
        sirenButton.setText("START EMERGENCY SIREN");
    }

    @Override
    protected void onDestroy() {
        stopSiren();
        super.onDestroy();
    }
}