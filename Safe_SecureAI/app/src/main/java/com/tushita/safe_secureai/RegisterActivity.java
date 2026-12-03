package com.tushita.safe_secureai;

import android.os.Bundle;
import android.util.Patterns;
import android.widget.RadioGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;
import android.graphics.Rect;
import android.view.View;
import android.view.ViewTreeObserver;
import android.widget.ScrollView;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;

import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.HashMap;
import java.util.Map;


public class RegisterActivity extends AppCompatActivity {

    private TextInputEditText fullNameInput, emailInput, phoneInput;
    private TextInputEditText emergencyContactInput, passwordInput, confirmPasswordInput;
    private RadioGroup accountTypeGroup;
    private MaterialButton registerButton;
    private TextView backToLogin;
    private FirebaseAuth firebaseAuth;

    private FirebaseFirestore firestore;

    @Override
    protected void onCreate(Bundle savedInstanceState) {

        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_register);
        firebaseAuth = FirebaseAuth.getInstance();
        firestore = FirebaseFirestore.getInstance();
        ScrollView registerScrollView = findViewById(R.id.registerScrollView);

        registerScrollView.getViewTreeObserver()
                .addOnGlobalLayoutListener(() -> {

                    Rect visibleArea = new Rect();
                    registerScrollView.getWindowVisibleDisplayFrame(visibleArea);

                    int screenHeight = registerScrollView.getRootView().getHeight();
                    int keyboardHeight = screenHeight - visibleArea.bottom;

                    if (keyboardHeight > screenHeight * 0.15) {
                        registerScrollView.setPadding(0, 0, 0, keyboardHeight);
                    } else {
                        registerScrollView.setPadding(0, 0, 0, 0);
                    }
                });

        fullNameInput = findViewById(R.id.fullNameInput);
        emailInput = findViewById(R.id.registerEmailInput);
        phoneInput = findViewById(R.id.phoneInput);
        emergencyContactInput = findViewById(R.id.emergencyContactInput);
        passwordInput = findViewById(R.id.registerPasswordInput);
        confirmPasswordInput = findViewById(R.id.confirmPasswordInput);
        accountTypeGroup = findViewById(R.id.accountTypeGroup);
        registerButton = findViewById(R.id.registerButton);
        backToLogin = findViewById(R.id.backToLogin);

        backToLogin.setOnClickListener(view -> finish());

        registerButton.setOnClickListener(view -> validateRegistration());
    }

    private void validateRegistration() {
        String name = getText(fullNameInput);
        String email = getText(emailInput);
        String phone = getText(phoneInput);
        String emergencyContact = getText(emergencyContactInput);
        String password = getText(passwordInput);
        String confirmPassword = getText(confirmPasswordInput);

        if (name.isEmpty()) {
            fullNameInput.setError("Please enter your full name");
            fullNameInput.requestFocus();
            return;
        }

        if (email.isEmpty() || !Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            emailInput.setError("Please enter a valid email address");
            emailInput.requestFocus();
            return;
        }

        if (phone.length() != 10) {
            phoneInput.setError("Enter a valid 10-digit phone number");
            phoneInput.requestFocus();
            return;
        }

        if (emergencyContact.length() != 10) {
            emergencyContactInput.setError("Enter a valid 10-digit emergency contact");
            emergencyContactInput.requestFocus();
            return;
        }

        if (phone.equals(emergencyContact)) {
            emergencyContactInput.setError("Emergency contact must be different");
            emergencyContactInput.requestFocus();
            return;
        }

        if (password.length() < 6) {
            passwordInput.setError("Password must contain at least 6 characters");
            passwordInput.requestFocus();
            return;
        }

        if (!password.equals(confirmPassword)) {
            confirmPasswordInput.setError("Passwords do not match");
            confirmPasswordInput.requestFocus();
            return;
        }

        String accountType =
                accountTypeGroup.getCheckedRadioButtonId() == R.id.volunteerRadioButton
                        ? "Volunteer" : "User";

        registerButton.setEnabled(false);
        registerButton.setText("CREATING ACCOUNT...");

        firebaseAuth.createUserWithEmailAndPassword(email, password)
                .addOnSuccessListener(authResult -> {

                    FirebaseUser user = firebaseAuth.getCurrentUser();

                    if (user == null) {
                        resetRegisterButton();
                        Toast.makeText(this,
                                "Unable to create user profile",
                                Toast.LENGTH_LONG).show();
                        return;
                    }

                    Map<String, Object> userProfile = new HashMap<>();
                    userProfile.put("uid", user.getUid());
                    userProfile.put("fullName", name);
                    userProfile.put("email", email);
                    userProfile.put("phone", phone);
                    userProfile.put("emergencyContact", emergencyContact);
                    userProfile.put("accountType", accountType);
                    userProfile.put("verifiedVolunteer", false);
                    userProfile.put("createdAt", FieldValue.serverTimestamp());

                    firestore.collection("users")
                            .document(user.getUid())
                            .set(userProfile)
                            .addOnSuccessListener(unused -> {
                                resetRegisterButton();



                                firebaseAuth.signOut();
                                finish();
                            })
                            .addOnFailureListener(exception -> {
                                resetRegisterButton();

                                user.delete();
                                firebaseAuth.signOut();

                                Toast.makeText(
                                        RegisterActivity.this,
                                        "Profile could not be saved: "
                                                + exception.getMessage(),
                                        Toast.LENGTH_LONG
                                ).show();
                            });
                })
                .addOnFailureListener(exception -> {
                    resetRegisterButton();

                    Toast.makeText(
                            RegisterActivity.this,
                            exception.getMessage(),
                            Toast.LENGTH_LONG
                    ).show();
                });
    }

    private String getText(TextInputEditText input) {
        return input.getText() == null
                ? ""
                : input.getText().toString().trim();
    }

    private void resetRegisterButton() {
        registerButton.setEnabled(true);
        registerButton.setText("CREATE ACCOUNT");
    }
}