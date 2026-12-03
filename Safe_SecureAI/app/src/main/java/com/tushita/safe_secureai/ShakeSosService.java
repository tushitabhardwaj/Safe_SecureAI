package com.tushita.safe_secureai;

import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Intent;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.os.Build;
import android.os.IBinder;

import androidx.annotation.Nullable;
import androidx.core.app.NotificationCompat;

public class ShakeSosService extends Service
        implements SensorEventListener {

    private static final String SERVICE_CHANNEL =
            "shake_sos_service_channel";

    private static final String ALERT_CHANNEL =
            "shake_sos_alert_channel";

    private static final int SERVICE_NOTIFICATION_ID = 7101;
    private static final int ALERT_NOTIFICATION_ID = 7102;

    private static final float SHAKE_THRESHOLD = 2.7f;
    private static final long SHAKE_DELAY = 600;
    private static final long SHAKE_WINDOW = 5000;

    private SensorManager sensorManager;
    private Sensor accelerometer;

    private int shakeCount = 0;
    private long firstShakeTime = 0;
    private long lastShakeTime = 0;

    @Override
    public void onCreate() {
        super.onCreate();

        createNotificationChannels();

        Intent openAppIntent =
                new Intent(this, ShakeSosActivity.class);

        PendingIntent openAppPendingIntent =
                PendingIntent.getActivity(
                        this,
                        100,
                        openAppIntent,
                        PendingIntent.FLAG_UPDATE_CURRENT
                                | PendingIntent.FLAG_IMMUTABLE
                );

        NotificationCompat.Builder serviceNotification =
                new NotificationCompat.Builder(
                        this,
                        SERVICE_CHANNEL
                )
                        .setSmallIcon(R.mipmap.ic_launcher)
                        .setContentTitle("Shake-to-SOS is active")
                        .setContentText(
                                "Shake your phone three times in an emergency"
                        )
                        .setOngoing(true)
                        .setContentIntent(openAppPendingIntent)
                        .setPriority(NotificationCompat.PRIORITY_LOW);

        startForeground(
                SERVICE_NOTIFICATION_ID,
                serviceNotification.build()
        );

        sensorManager =
                (SensorManager) getSystemService(SENSOR_SERVICE);

        accelerometer = sensorManager.getDefaultSensor(
                Sensor.TYPE_ACCELEROMETER
        );

        if (accelerometer != null) {
            sensorManager.registerListener(
                    this,
                    accelerometer,
                    SensorManager.SENSOR_DELAY_NORMAL
            );
        } else {
            stopSelf();
        }
    }

    @Override
    public int onStartCommand(
            Intent intent,
            int flags,
            int startId
    ) {
        return START_STICKY;
    }

    @Override
    public void onSensorChanged(SensorEvent event) {
        float x = event.values[0];
        float y = event.values[1];
        float z = event.values[2];

        float gravityForce = (float) Math.sqrt(
                x * x + y * y + z * z
        ) / SensorManager.GRAVITY_EARTH;

        long currentTime = System.currentTimeMillis();

        if (gravityForce > SHAKE_THRESHOLD
                && currentTime - lastShakeTime > SHAKE_DELAY) {

            lastShakeTime = currentTime;

            if (shakeCount == 0
                    || currentTime - firstShakeTime > SHAKE_WINDOW) {
                shakeCount = 1;
                firstShakeTime = currentTime;
            } else {
                shakeCount++;
            }

            if (shakeCount >= 3) {
                showEmergencyAlertNotification();
                resetShakeCounter();
            }
        }
    }

    private void showEmergencyAlertNotification() {
        Intent confirmationIntent =
                new Intent(this, ShakeSosActivity.class);

        confirmationIntent.putExtra(
                "open_sos_confirmation",
                true
        );

        confirmationIntent.setFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK
                        | Intent.FLAG_ACTIVITY_CLEAR_TOP
                        | Intent.FLAG_ACTIVITY_SINGLE_TOP
        );

        PendingIntent confirmationPendingIntent =
                PendingIntent.getActivity(
                        this,
                        101,
                        confirmationIntent,
                        PendingIntent.FLAG_UPDATE_CURRENT
                                | PendingIntent.FLAG_IMMUTABLE
                );

        NotificationCompat.Builder alertNotification =
                new NotificationCompat.Builder(
                        this,
                        ALERT_CHANNEL
                )
                        .setSmallIcon(R.mipmap.ic_launcher)
                        .setContentTitle("Emergency shake detected")
                        .setContentText(
                                "Tap to confirm or cancel the SOS alert"
                        )
                        .setPriority(NotificationCompat.PRIORITY_HIGH)
                        .setAutoCancel(true)
                        .setContentIntent(confirmationPendingIntent);

        NotificationManager notificationManager =
                (NotificationManager) getSystemService(
                        NOTIFICATION_SERVICE
                );

        notificationManager.notify(
                ALERT_NOTIFICATION_ID,
                alertNotification.build()
        );
    }

    private void resetShakeCounter() {
        shakeCount = 0;
        firstShakeTime = 0;
        lastShakeTime = 0;
    }

    private void createNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel serviceChannel =
                    new NotificationChannel(
                            SERVICE_CHANNEL,
                            "Shake SOS protection",
                            NotificationManager.IMPORTANCE_LOW
                    );

            serviceChannel.setDescription(
                    "Keeps background shake detection active"
            );

            NotificationChannel alertChannel =
                    new NotificationChannel(
                            ALERT_CHANNEL,
                            "Emergency shake alerts",
                            NotificationManager.IMPORTANCE_HIGH
                    );

            alertChannel.setDescription(
                    "Alerts when an emergency shake is detected"
            );

            NotificationManager manager =
                    getSystemService(NotificationManager.class);

            manager.createNotificationChannel(serviceChannel);
            manager.createNotificationChannel(alertChannel);
        }
    }

    @Override
    public void onAccuracyChanged(
            Sensor sensor,
            int accuracy
    ) {
        // No action required
    }

    @Override
    public void onDestroy() {
        if (sensorManager != null) {
            sensorManager.unregisterListener(this);
        }

        super.onDestroy();
    }

    @Nullable
    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}