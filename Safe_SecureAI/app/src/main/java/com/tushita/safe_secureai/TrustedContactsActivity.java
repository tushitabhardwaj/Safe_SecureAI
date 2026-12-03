package com.tushita.safe_secureai;

import android.os.Bundle;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.HashMap;
import java.util.Map;

public class TrustedContactsActivity extends AppCompatActivity {

    private TextInputEditText primaryNameInput;
    private TextInputEditText primaryPhoneInput;
    private TextInputEditText secondNameInput;
    private TextInputEditText secondPhoneInput;
    private TextInputEditText thirdNameInput;
    private TextInputEditText thirdPhoneInput;

    private MaterialButton saveContactsButton;
    private TextView backButton;

    private FirebaseAuth firebaseAuth;
    private FirebaseFirestore firestore;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_trusted_contacts);

        firebaseAuth = FirebaseAuth.getInstance();
        firestore = FirebaseFirestore.getInstance();

        primaryNameInput =
                findViewById(R.id.primaryContactNameInput);
        primaryPhoneInput =
                findViewById(R.id.primaryContactPhoneInput);

        secondNameInput =
                findViewById(R.id.secondContactNameInput);
        secondPhoneInput =
                findViewById(R.id.secondContactPhoneInput);

        thirdNameInput =
                findViewById(R.id.thirdContactNameInput);
        thirdPhoneInput =
                findViewById(R.id.thirdContactPhoneInput);

        saveContactsButton =
                findViewById(R.id.saveContactsButton);
        backButton = findViewById(R.id.backButton);

        backButton.setOnClickListener(view -> finish());

        saveContactsButton.setOnClickListener(
                view -> validateAndSaveContacts()
        );

        loadExistingContacts();
    }

    private void loadExistingContacts() {
        FirebaseUser user = firebaseAuth.getCurrentUser();

        if (user == null) {
            finish();
            return;
        }

        firestore.collection("users")
                .document(user.getUid())
                .get()
                .addOnSuccessListener(document -> {
                    if (!document.exists()) {
                        return;
                    }

                    String oldEmergencyContact =
                            document.getString("emergencyContact");

                    Object contactsObject =
                            document.get("trustedContacts");

                    if (contactsObject instanceof Map) {
                        Map<?, ?> contacts =
                                (Map<?, ?>) contactsObject;

                        setInput(
                                primaryNameInput,
                                contacts.get("primaryName")
                        );
                        setInput(
                                primaryPhoneInput,
                                contacts.get("primaryPhone")
                        );
                        setInput(
                                secondNameInput,
                                contacts.get("secondName")
                        );
                        setInput(
                                secondPhoneInput,
                                contacts.get("secondPhone")
                        );
                        setInput(
                                thirdNameInput,
                                contacts.get("thirdName")
                        );
                        setInput(
                                thirdPhoneInput,
                                contacts.get("thirdPhone")
                        );
                    }

                    if (getText(primaryPhoneInput).isEmpty()
                            && oldEmergencyContact != null) {
                        primaryPhoneInput.setText(
                                oldEmergencyContact
                        );
                    }
                })
                .addOnFailureListener(error ->
                        Toast.makeText(
                                this,
                                "Unable to load contacts",
                                Toast.LENGTH_LONG
                        ).show()
                );
    }

    private void validateAndSaveContacts() {
        String primaryName = getText(primaryNameInput);
        String primaryPhone = getText(primaryPhoneInput);

        String secondName = getText(secondNameInput);
        String secondPhone = getText(secondPhoneInput);

        String thirdName = getText(thirdNameInput);
        String thirdPhone = getText(thirdPhoneInput);

        if (primaryName.isEmpty()) {
            primaryNameInput.setError(
                    "Enter primary contact name"
            );
            primaryNameInput.requestFocus();
            return;
        }

        if (primaryPhone.length() != 10) {
            primaryPhoneInput.setError(
                    "Enter a valid 10-digit number"
            );
            primaryPhoneInput.requestFocus();
            return;
        }

        if (!validateOptionalContact(
                secondName,
                secondPhone,
                secondNameInput,
                secondPhoneInput)) {
            return;
        }

        if (!validateOptionalContact(
                thirdName,
                thirdPhone,
                thirdNameInput,
                thirdPhoneInput)) {
            return;
        }

        if ((!secondPhone.isEmpty()
                && primaryPhone.equals(secondPhone))
                || (!thirdPhone.isEmpty()
                && primaryPhone.equals(thirdPhone))
                || (!secondPhone.isEmpty()
                && secondPhone.equals(thirdPhone))) {

            Toast.makeText(
                    this,
                    "Each trusted contact must have a different number",
                    Toast.LENGTH_LONG
            ).show();
            return;
        }

        saveContacts(
                primaryName,
                primaryPhone,
                secondName,
                secondPhone,
                thirdName,
                thirdPhone
        );
    }

    private boolean validateOptionalContact(
            String name,
            String phone,
            TextInputEditText nameInput,
            TextInputEditText phoneInput) {

        if (name.isEmpty() && phone.isEmpty()) {
            return true;
        }

        if (name.isEmpty()) {
            nameInput.setError("Enter contact name");
            nameInput.requestFocus();
            return false;
        }

        if (phone.length() != 10) {
            phoneInput.setError(
                    "Enter a valid 10-digit number"
            );
            phoneInput.requestFocus();
            return false;
        }

        return true;
    }

    private void saveContacts(
            String primaryName,
            String primaryPhone,
            String secondName,
            String secondPhone,
            String thirdName,
            String thirdPhone) {

        FirebaseUser user = firebaseAuth.getCurrentUser();

        if (user == null) {
            return;
        }

        saveContactsButton.setEnabled(false);
        saveContactsButton.setText("SAVING...");

        Map<String, Object> trustedContacts = new HashMap<>();
        trustedContacts.put("primaryName", primaryName);
        trustedContacts.put("primaryPhone", primaryPhone);
        trustedContacts.put("secondName", secondName);
        trustedContacts.put("secondPhone", secondPhone);
        trustedContacts.put("thirdName", thirdName);
        trustedContacts.put("thirdPhone", thirdPhone);

        Map<String, Object> updates = new HashMap<>();
        updates.put("emergencyContact", primaryPhone);
        updates.put("trustedContacts", trustedContacts);

        firestore.collection("users")
                .document(user.getUid())
                .update(updates)
                .addOnSuccessListener(unused -> {
                    resetSaveButton();

                    Toast.makeText(
                            this,
                            "Trusted contacts saved",
                            Toast.LENGTH_LONG
                    ).show();
                })
                .addOnFailureListener(error -> {
                    resetSaveButton();

                    Toast.makeText(
                            this,
                            "Unable to save contacts",
                            Toast.LENGTH_LONG
                    ).show();
                });
    }

    private void resetSaveButton() {
        saveContactsButton.setEnabled(true);
        saveContactsButton.setText("SAVE TRUSTED CONTACTS");
    }

    private String getText(TextInputEditText input) {
        return input.getText() == null
                ? ""
                : input.getText().toString().trim();
    }

    private void setInput(
            TextInputEditText input,
            Object value) {

        if (value != null) {
            input.setText(String.valueOf(value));
        }
    }
}