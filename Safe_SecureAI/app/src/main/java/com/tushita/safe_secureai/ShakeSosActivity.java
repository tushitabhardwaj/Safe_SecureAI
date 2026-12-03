package com.tushita.safe_secureai;

import android.Manifest;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.google.android.material.materialswitch.MaterialSwitch;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;

public class ShakeSosActivity extends AppCompatActivity {

    private MaterialSwitch shakeSosSwitch;
    private TextView shakeStatusText;
    private SharedPreferences preferences;

    private final ActivityResultLauncher<String> notificationPermissionLauncher =
            registerForActivityResult(
                    new ActivityResultContracts.RequestPermission(),
                    granted -> {
                        if (granted) {
                            startShakeService();
                        } else {
                            shakeSosSwitch.setChecked(false);

                            Toast.makeText(
                                    this,
                                    "Notification permission is required for background protection",
                                    Toast.LENGTH_LONG
                            ).show();
                        }
                    }
            );

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_shake_sos);

        shakeSosSwitch = findViewById(R.id.shakeSosSwitch);
        shakeStatusText = findViewById(R.id.shakeStatusText);

        TextView shakeCountText =
                findViewById(R.id.shakeCountText);

        findViewById(R.id.cancelSosButton)
                .setVisibility(View.GONE);

        findViewById(R.id.shakeBackButton)
                .setOnClickListener(view -> finish());

        shakeCountText.setText(
                "Background monitoring ready"
        );

        preferences = getSharedPreferences(
                "shake_sos_preferences",
                MODE_PRIVATE
        );

        boolean enabled = preferences.getBoolean(
                "shake_sos_enabled",
                false
        );

        shakeSosSwitch.setChecked(enabled);
        updateStatus(enabled);

        shakeSosSwitch.setOnCheckedChangeListener(
                (buttonView, isChecked) -> {
                    if (isChecked) {
                        requestPermissionAndStartService();
                    } else {
                        stopShakeService();
                    }
                }
        );

        if (enabled) {
            requestPermissionAndStartService();
        }

        handleSosIntent(getIntent());
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        handleSosIntent(intent);
    }

    private void requestPermissionAndStartService() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                && ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
        ) != PackageManager.PERMISSION_GRANTED) {

            notificationPermissionLauncher.launch(
                    Manifest.permission.POST_NOTIFICATIONS
            );

        } else {
            startShakeService();
        }
    }

    private void startShakeService() {
        Intent serviceIntent =
                new Intent(this, ShakeSosService.class);

        ContextCompat.startForegroundService(
                this,
                serviceIntent
        );

        preferences.edit()
                .putBoolean("shake_sos_enabled", true)
                .apply();

        updateStatus(true);
    }

    private void stopShakeService() {
        Intent serviceIntent =
                new Intent(this, ShakeSosService.class);

        stopService(serviceIntent);

        preferences.edit()
                .putBoolean("shake_sos_enabled", false)
                .apply();

        updateStatus(false);
    }

    private void updateStatus(boolean enabled) {
        if (enabled) {
            shakeStatusText.setText(
                    "Background Shake-to-SOS protection is active"
            );
        } else {
            shakeStatusText.setText(
                    "Shake detection is disabled"
            );
        }
    }

    private void handleSosIntent(Intent intent) {
        if (intent != null
                && intent.getBooleanExtra(
                "open_sos_confirmation",
                false
        )) {
            intent.removeExtra("open_sos_confirmation");
            showSosConfirmation();
        }
    }

    private void showSosConfirmation() {
        new AlertDialog.Builder(this)
                .setTitle("Send emergency SOS?")
                .setMessage(
                        "Do you want to open an emergency message for your trusted contact?"
                )
                .setPositiveButton(
                        "Send SOS",
                        (dialog, which) -> openEmergencyMessage()
                )
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void openEmergencyMessage() {
        if (FirebaseAuth.getInstance().getCurrentUser() == null) {
            Toast.makeText(
                    this,
                    "Please login again",
                    Toast.LENGTH_LONG
            ).show();
            return;
        }

        String userId = FirebaseAuth.getInstance()
                .getCurrentUser()
                .getUid();

        FirebaseFirestore.getInstance()
                .collection("users")
                .document(userId)
                .get()
                .addOnSuccessListener(document -> {
                    String contact =
                            document.getString("emergencyContact");

                    if (contact == null
                            || contact.trim().isEmpty()) {
                        Toast.makeText(
                                this,
                                "Trusted contact is not configured",
                                Toast.LENGTH_LONG
                        ).show();
                        return;
                    }

                    String message =
                            "EMERGENCY SOS from Safe Secure AI! "
                                    + "I may need immediate help. "
                                    + "Please contact me immediately.";

                    Intent smsIntent =
                            new Intent(Intent.ACTION_SENDTO);

                    smsIntent.setData(
                            Uri.parse(
                                    "smsto:" + Uri.encode(contact)
                            )
                    );

                    smsIntent.putExtra("sms_body", message);
                    startActivity(smsIntent);
                })
                .addOnFailureListener(error ->
                        Toast.makeText(
                                this,
                                "Unable to load trusted contact",
                                Toast.LENGTH_LONG
                        ).show()
                );
    }
}