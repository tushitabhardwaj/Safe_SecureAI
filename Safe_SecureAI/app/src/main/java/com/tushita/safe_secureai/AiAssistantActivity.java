package com.tushita.safe_secureai;

import android.content.Intent;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.textfield.TextInputEditText;
import com.google.firebase.ai.java.ChatFutures;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class AiAssistantActivity extends AppCompatActivity {

    public static final String EXTRA_INITIAL_PROMPT = "initial_prompt";

    private ScrollView chatScrollView;
    private LinearLayout chatContainer;
    private TextInputEditText messageInput;
    private MaterialButton sendButton;
    private TextView statusSubtitle;

    private ChatFutures chatFutures;
    private boolean isSending = false;
    private MaterialCardView loadingBubble;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_ai_assistant);

        chatScrollView = findViewById(R.id.aiChatScrollView);
        chatContainer = findViewById(R.id.aiChatContainer);
        messageInput = findViewById(R.id.aiMessageInput);
        sendButton = findViewById(R.id.aiSendButton);
        statusSubtitle = findViewById(R.id.aiStatusSubtitle);

        findViewById(R.id.aiBackButton).setOnClickListener(v -> finish());
        findViewById(R.id.aiQuickCall112Button).setOnClickListener(v -> {
            Intent intent = new Intent(Intent.ACTION_DIAL, Uri.parse("tel:112"));
            startActivity(intent);
        });

        setupQuickPrompts();
        initChatSession();

        addBubble(
                "Hi, I'm Safe Secure AI. Tell me what's happening or tap a quick topic above.\n\n"
                        + "If you are in immediate physical danger, tap CALL 112 above or trigger SOS.",
                false
        );

        sendButton.setOnClickListener(v -> {
            String text = messageInput.getText() == null
                    ? ""
                    : messageInput.getText().toString().trim();
            if (text.isEmpty()) {
                Toast.makeText(this, "Enter a message", Toast.LENGTH_SHORT).show();
                return;
            }
            messageInput.setText("");
            sendUserPrompt(text);
        });

        String initialPrompt = getIntent().getStringExtra(EXTRA_INITIAL_PROMPT);
        if (initialPrompt != null && !initialPrompt.trim().isEmpty()) {
            sendUserPrompt(initialPrompt.trim());
        }
    }

    private void setupQuickPrompts() {
        findViewById(R.id.promptWalkingNight).setOnClickListener(v ->
                sendUserPrompt("I am walking alone at night and feel unsafe. What should I do right now?")
        );
        findViewById(R.id.promptFollowing).setOnClickListener(v ->
                sendUserPrompt("I think someone is following me. Give me immediate safe steps.")
        );
        findViewById(R.id.promptCrowd).setOnClickListener(v ->
                sendUserPrompt("I am in a very dense crowd with stampede risk. How do I stay safe?")
        );
        findViewById(R.id.promptEvidence).setOnClickListener(v ->
                sendUserPrompt("What evidence should I capture safely if an incident happens?")
        );
    }

    private void initChatSession() {
        String timeInfo = new SimpleDateFormat("EEE hh:mm a", Locale.getDefault())
                .format(new Date());
        String context = "Local time: " + timeInfo
                + ". App features available to the user: Quick SOS, 112 Call, Safe Journey live tracking, "
                + "AI Fake Call, Audio Distress Detector, Shake-to-SOS, Crowd Risk Monitor, and Evidence Recorder.";

        try {
            chatFutures = SafeAiClient.startSafetyAssistantChat(context);
        } catch (Exception e) {
            chatFutures = null;
            statusSubtitle.setText("Offline safety mode • Gemini unavailable");
        }
    }

    private void sendUserPrompt(String prompt) {
        if (isSending) {
            Toast.makeText(this, "Please wait for the current response", Toast.LENGTH_SHORT).show();
            return;
        }

        addBubble(prompt, true);

        if (chatFutures == null) {
            addBubble(getOfflineSafetyFallback(prompt), false);
            return;
        }

        isSending = true;
        sendButton.setEnabled(false);
        loadingBubble = addBubble("Thinking...", false);

        SafeAiClient.sendChatMessage(chatFutures, prompt, new SafeAiClient.TextCallback() {
            @Override
            public void onSuccess(String text) {
                isSending = false;
                sendButton.setEnabled(true);
                removeLoadingBubble();
                statusSubtitle.setText("Powered by Gemini • Connected");
                addBubble(text, false);
            }

            @Override
            public void onError(String errorMessage) {
                isSending = false;
                sendButton.setEnabled(true);
                removeLoadingBubble();
                statusSubtitle.setText("Offline safety fallback active");
                addBubble(getOfflineSafetyFallback(prompt)
                        + "\n\n(Note: Live Gemini is currently unreachable: " + errorMessage + ")", false);
            }
        });
    }

    private void removeLoadingBubble() {
        if (loadingBubble != null) {
            chatContainer.removeView(loadingBubble);
            loadingBubble = null;
        }
    }

    private MaterialCardView addBubble(String message, boolean isUser) {
        MaterialCardView card = new MaterialCardView(this);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
        );
        params.topMargin = dp(8);
        params.bottomMargin = dp(4);
        params.gravity = isUser ? Gravity.END : Gravity.START;
        if (isUser) {
            params.leftMargin = dp(48);
        } else {
            params.rightMargin = dp(32);
        }
        card.setLayoutParams(params);
        card.setRadius(dp(16));
        card.setCardElevation(0);

        if (isUser) {
            card.setCardBackgroundColor(Color.parseColor("#087E8B"));
            card.setStrokeWidth(0);
        } else {
            card.setCardBackgroundColor(Color.parseColor("#10293B"));
            card.setStrokeColor(Color.parseColor("#1E495A"));
            card.setStrokeWidth(dp(1));
        }

        TextView textView = new TextView(this);
        textView.setText(message);
        textView.setTextColor(Color.WHITE);
        textView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        textView.setLineSpacing(dp(2), 1.1f);
        textView.setPadding(dp(14), dp(10), dp(14), dp(10));

        card.addView(textView);
        chatContainer.addView(card);

        chatScrollView.post(() -> chatScrollView.fullScroll(View.FOCUS_DOWN));
        return card;
    }

    private String getOfflineSafetyFallback(String prompt) {
        String lower = prompt.toLowerCase(Locale.US);
        if (lower.contains("follow")) {
            return "If someone is following you:\n"
                    + "• Do NOT go directly home—head toward a busy, well-lit shop, pharmacy, or security post.\n"
                    + "• Start Fake Call (with AI voice) or Safe Journey to share your live GPS.\n"
                    + "• Cross the street or change direction to confirm, and call 112 if they persist.";
        }
        if (lower.contains("crowd") || lower.contains("stampede")) {
            return "In a dense crowd or stampede risk:\n"
                    + "• Move diagonally toward the outer edges of the crowd, not directly against the flow.\n"
                    + "• Keep your hands up near your chest like a boxer to protect breathing space.\n"
                    + "• Stay on your feet; avoid stopping to pick up dropped items.";
        }
        if (lower.contains("evidence")) {
            return "Capturing safety evidence safely:\n"
                    + "• Your safety comes first—only record if it won't escalate danger.\n"
                    + "• Use Record Audio discreetly in Safety Evidence or capture clear landmarks/vehicle plates.\n"
                    + "• Submit an Incident Report with your GPS location as soon as you reach a safe spot.";
        }
        return "Immediate safety checklist:\n"
                + "• Move to a well-lit public place with people or CCTV.\n"
                + "• Start Safe Journey so trusted contacts see your live location.\n"
                + "• Use Fake Call (AI Voice) or Audio Distress Detection in Women Safety Toolkit.\n"
                + "• If in immediate danger, tap CALL 112 or hold SOS on the home screen.";
    }

    private int dp(int value) {
        return Math.round(TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP,
                value,
                getResources().getDisplayMetrics()
        ));
    }
}
