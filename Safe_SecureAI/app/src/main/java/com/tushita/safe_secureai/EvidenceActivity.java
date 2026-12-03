package com.tushita.safe_secureai;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.media.MediaRecorder;
import android.os.Bundle;
import android.os.Environment;
import android.provider.MediaStore;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import java.io.File;
import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class EvidenceActivity extends AppCompatActivity {

    private TextView evidenceStatusText;
    private Button recordAudioButton;

    private MediaRecorder mediaRecorder;
    private boolean isRecording = false;
    private String audioFilePath;

    private final ActivityResultLauncher<Intent> photoLauncher =
            registerForActivityResult(
                    new ActivityResultContracts.StartActivityForResult(),
                    result -> {
                        if (result.getResultCode() == RESULT_OK) {
                            evidenceStatusText.setText(
                                    "Photo captured successfully"
                            );
                        }
                    }
            );

    private final ActivityResultLauncher<Intent> videoLauncher =
            registerForActivityResult(
                    new ActivityResultContracts.StartActivityForResult(),
                    result -> {
                        if (result.getResultCode() == RESULT_OK) {
                            evidenceStatusText.setText(
                                    "Video recorded successfully"
                            );
                        }
                    }
            );

    private final ActivityResultLauncher<String> microphonePermissionLauncher =
            registerForActivityResult(
                    new ActivityResultContracts.RequestPermission(),
                    granted -> {
                        if (granted) {
                            startAudioRecording();
                        } else {
                            Toast.makeText(
                                    this,
                                    "Microphone permission is required",
                                    Toast.LENGTH_LONG
                            ).show();
                        }
                    }
            );

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_evidence);

        evidenceStatusText =
                findViewById(R.id.evidenceStatusText);

        recordAudioButton =
                findViewById(R.id.recordAudioButton);

        findViewById(R.id.evidenceBackButton)
                .setOnClickListener(view -> finish());

        findViewById(R.id.capturePhotoButton)
                .setOnClickListener(view -> capturePhoto());

        findViewById(R.id.recordVideoButton)
                .setOnClickListener(view -> recordVideo());

        recordAudioButton.setOnClickListener(view -> handleAudioButton());
    }

    private void capturePhoto() {
        Intent intent = new Intent(MediaStore.ACTION_IMAGE_CAPTURE);

        if (intent.resolveActivity(getPackageManager()) != null) {
            photoLauncher.launch(intent);
        } else {
            Toast.makeText(
                    this,
                    "Camera app is unavailable",
                    Toast.LENGTH_SHORT
            ).show();
        }
    }

    private void recordVideo() {
        Intent intent = new Intent(MediaStore.ACTION_VIDEO_CAPTURE);

        intent.putExtra(MediaStore.EXTRA_DURATION_LIMIT, 60);
        intent.putExtra(MediaStore.EXTRA_VIDEO_QUALITY, 1);

        if (intent.resolveActivity(getPackageManager()) != null) {
            videoLauncher.launch(intent);
        } else {
            Toast.makeText(
                    this,
                    "Camera app is unavailable",
                    Toast.LENGTH_SHORT
            ).show();
        }
    }

    private void handleAudioButton() {
        if (isRecording) {
            stopAudioRecording();
            return;
        }

        if (ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED) {
            startAudioRecording();
        } else {
            microphonePermissionLauncher.launch(
                    Manifest.permission.RECORD_AUDIO
            );
        }
    }

    private void startAudioRecording() {
        File audioDirectory =
                getExternalFilesDir(Environment.DIRECTORY_MUSIC);

        if (audioDirectory == null) {
            audioDirectory = getFilesDir();
        }

        String timeStamp = new SimpleDateFormat(
                "yyyyMMdd_HHmmss",
                Locale.getDefault()
        ).format(new Date());

        File audioFile = new File(
                audioDirectory,
                "SafetyEvidence_" + timeStamp + ".m4a"
        );

        audioFilePath = audioFile.getAbsolutePath();

        mediaRecorder = new MediaRecorder();

        try {
            mediaRecorder.setAudioSource(
                    MediaRecorder.AudioSource.MIC
            );

            mediaRecorder.setOutputFormat(
                    MediaRecorder.OutputFormat.MPEG_4
            );

            mediaRecorder.setAudioEncoder(
                    MediaRecorder.AudioEncoder.AAC
            );

            mediaRecorder.setOutputFile(audioFilePath);
            mediaRecorder.prepare();
            mediaRecorder.start();

            isRecording = true;

            recordAudioButton.setText("STOP AND SAVE AUDIO");
            evidenceStatusText.setText("Audio recording in progress...");

        } catch (IOException | RuntimeException error) {
            releaseRecorder();

            Toast.makeText(
                    this,
                    "Unable to start audio recording",
                    Toast.LENGTH_LONG
            ).show();
        }
    }

    private void stopAudioRecording() {
        try {
            mediaRecorder.stop();

            evidenceStatusText.setText(
                    "Audio saved successfully\n" + audioFilePath
            );

            Toast.makeText(
                    this,
                    "Audio evidence saved",
                    Toast.LENGTH_SHORT
            ).show();

        } catch (RuntimeException error) {
            evidenceStatusText.setText(
                    "Recording was too short. Please try again."
            );
        } finally {
            isRecording = false;
            recordAudioButton.setText("RECORD AUDIO");
            releaseRecorder();
        }
    }

    private void releaseRecorder() {
        if (mediaRecorder != null) {
            mediaRecorder.reset();
            mediaRecorder.release();
            mediaRecorder = null;
        }
    }

    @Override
    protected void onDestroy() {
        if (isRecording) {
            try {
                mediaRecorder.stop();
            } catch (RuntimeException ignored) {
            }

            isRecording = false;
        }

        releaseRecorder();
        super.onDestroy();
    }
}