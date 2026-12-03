package com.tushita.safe_secureai;

import android.Manifest;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.location.Location;
import android.os.Build;
import android.os.IBinder;
import android.os.Looper;

import androidx.annotation.Nullable;
import androidx.core.app.ActivityCompat;
import androidx.core.app.NotificationCompat;

import com.google.android.gms.location.FusedLocationProviderClient;
import com.google.android.gms.location.LocationCallback;
import com.google.android.gms.location.LocationRequest;
import com.google.android.gms.location.LocationResult;
import com.google.android.gms.location.LocationServices;
import com.google.android.gms.location.Priority;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.GeoPoint;

import java.util.HashMap;
import java.util.Map;

public class JourneyTrackingService extends Service {

    public static final String EXTRA_JOURNEY_ID = "journey_id";

    private static final String CHANNEL_ID =
            "safe_journey_tracking";

    private static final int NOTIFICATION_ID = 101;

    private FusedLocationProviderClient locationClient;
    private LocationCallback locationCallback;
    private FirebaseFirestore firestore;

    private String journeyId;

    @Override
    public void onCreate() {
        super.onCreate();

        locationClient =
                LocationServices.getFusedLocationProviderClient(this);

        firestore = FirebaseFirestore.getInstance();

        createNotificationChannel();
        createLocationCallback();
    }

    @Override
    public int onStartCommand(
            Intent intent,
            int flags,
            int startId) {

        if (intent == null) {
            stopSelf();
            return START_NOT_STICKY;
        }

        journeyId =
                intent.getStringExtra(EXTRA_JOURNEY_ID);

        if (journeyId == null || journeyId.isEmpty()) {
            stopSelf();
            return START_NOT_STICKY;
        }

        startForeground(
                NOTIFICATION_ID,
                createTrackingNotification()
        );

        startLocationUpdates();

        return START_NOT_STICKY;
    }

    private Notification createTrackingNotification() {
        Intent openAppIntent =
                new Intent(this, SafeJourneyActivity.class);

        PendingIntent pendingIntent = PendingIntent.getActivity(
                this,
                0,
                openAppIntent,
                PendingIntent.FLAG_UPDATE_CURRENT
                        | PendingIntent.FLAG_IMMUTABLE
        );

        return new NotificationCompat.Builder(this, CHANNEL_ID)
                .setSmallIcon(
                        android.R.drawable.ic_menu_mylocation
                )
                .setContentTitle("Safe Journey is active")
                .setContentText(
                        "Your live location is being updated securely"
                )
                .setContentIntent(pendingIntent)
                .setOngoing(true)
                .setPriority(NotificationCompat.PRIORITY_LOW)
                .setCategory(NotificationCompat.CATEGORY_SERVICE)
                .build();
    }

    private void createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel =
                    new NotificationChannel(
                            CHANNEL_ID,
                            "Safe Journey Tracking",
                            NotificationManager.IMPORTANCE_LOW
                    );

            channel.setDescription(
                    "Shows when Safe Journey location tracking is active"
            );

            NotificationManager manager =
                    getSystemService(NotificationManager.class);

            manager.createNotificationChannel(channel);
        }
    }

    private void createLocationCallback() {
        locationCallback = new LocationCallback() {
            @Override
            public void onLocationResult(
                    LocationResult locationResult) {

                Location location =
                        locationResult.getLastLocation();

                if (location != null && journeyId != null) {
                    updateLocationInFirestore(location);
                }
            }
        };
    }

    private void startLocationUpdates() {
        boolean fineLocationGranted =
                ActivityCompat.checkSelfPermission(
                        this,
                        Manifest.permission.ACCESS_FINE_LOCATION
                ) == PackageManager.PERMISSION_GRANTED;

        boolean coarseLocationGranted =
                ActivityCompat.checkSelfPermission(
                        this,
                        Manifest.permission.ACCESS_COARSE_LOCATION
                ) == PackageManager.PERMISSION_GRANTED;

        if (!fineLocationGranted && !coarseLocationGranted) {
            stopSelf();
            return;
        }

        LocationRequest request =
                new LocationRequest.Builder(
                        Priority.PRIORITY_HIGH_ACCURACY,
                        10000
                )
                        .setMinUpdateIntervalMillis(5000)
                        .build();

        locationClient.requestLocationUpdates(
                request,
                locationCallback,
                Looper.getMainLooper()
        );
    }

    private void updateLocationInFirestore(Location location) {
        if (journeyId == null) {
            return;
        }

        Map<String, Object> updates = new HashMap<>();

        updates.put(
                "latestLocation",
                new GeoPoint(
                        location.getLatitude(),
                        location.getLongitude()
                )
        );

        updates.put("accuracy", location.getAccuracy());
        updates.put("updatedAt", FieldValue.serverTimestamp());

        firestore.collection("journeys")
                .document(journeyId)
                .update(updates);
    }

    @Override
    public void onDestroy() {
        if (locationClient != null
                && locationCallback != null) {

            locationClient.removeLocationUpdates(
                    locationCallback
            );
        }

        super.onDestroy();
    }

    @Nullable
    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}