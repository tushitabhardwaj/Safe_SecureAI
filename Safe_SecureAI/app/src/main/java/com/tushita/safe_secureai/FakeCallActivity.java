package com.tushita.safe_secureai;

import android.media.MediaPlayer;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.button.MaterialButton;

import java.util.Locale;

public class FakeCallActivity extends AppCompatActivity {

    private TextView fakeCallLabel;
    private LinearLayout callActionLayout;
    private MaterialButton acceptFakeCallButton;
    private MaterialButton rejectFakeCallButton;

    private MediaPlayer ringtonePlayer;
    private final Handler callTimerHandler =
            new Handler(Looper.getMainLooper());

    private int callSeconds = 0;
    private boolean callAccepted = false;

    private final Runnable callTimerRunnable = new Runnable() {
        @Override
        public void run() {
            if (!callAccepted) {
                return;
            }

            callSeconds++;

            int minutes = callSeconds / 60;
            int seconds = callSeconds % 60;

            fakeCallLabel.setText(
                    String.format(
                            Locale.getDefault(),
                            "%02d:%02d",
                            minutes,
                            seconds
                    )
            );

            callTimerHandler.postDelayed(this, 1000);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_fake_call);

        fakeCallLabel = findViewById(R.id.fakeCallLabel);
        callActionLayout = findViewById(R.id.callActionLayout);
        acceptFakeCallButton =
                findViewById(R.id.acceptFakeCallButton);
        rejectFakeCallButton =
                findViewById(R.id.rejectFakeCallButton);

        startRingtone();

        rejectFakeCallButton.setOnClickListener(view -> {
            stopRingtone();
            finish();
        });

        acceptFakeCallButton.setOnClickListener(view -> {
            stopRingtone();

            callAccepted = true;
            callSeconds = 0;

            fakeCallLabel.setText("00:00");
            callActionLayout.setVisibility(View.GONE);

            callTimerHandler.postDelayed(
                    callTimerRunnable,
                    1000
            );
        });
    }

    private void startRingtone() {
        Uri ringtoneUri = RingtoneManager.getDefaultUri(
                RingtoneManager.TYPE_RINGTONE
        );

        if (ringtoneUri == null) {
            ringtoneUri = RingtoneManager.getDefaultUri(
                    RingtoneManager.TYPE_NOTIFICATION
            );
        }

        ringtonePlayer = MediaPlayer.create(this, ringtoneUri);

        if (ringtonePlayer != null) {
            ringtonePlayer.setLooping(true);
            ringtonePlayer.start();
        }
    }

    private void stopRingtone() {
        if (ringtonePlayer != null) {
            if (ringtonePlayer.isPlaying()) {
                ringtonePlayer.stop();
            }

            ringtonePlayer.release();
            ringtonePlayer = null;
        }
    }

    @Override
    protected void onDestroy() {
        callAccepted = false;
        callTimerHandler.removeCallbacks(callTimerRunnable);
        stopRingtone();
        super.onDestroy();
    }
}