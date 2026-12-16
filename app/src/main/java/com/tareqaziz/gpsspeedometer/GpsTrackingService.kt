package com.tareqaziz.gpsspeedometer

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.Bundle
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import java.util.Locale

class GpsTrackingService : Service(), LocationListener {
    private lateinit var locationManager: LocationManager
    private var maxSpeedKmh = 0f
    private var totalDistanceM = 0f
    private var previousLocation: Location? = null
    private var startedAt = 0L

    override fun onCreate() {
        super.onCreate()
        locationManager = getSystemService(Context.LOCATION_SERVICE) as LocationManager
        startedAt = System.currentTimeMillis()
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopTracking()
            return START_NOT_STICKY
        }
        startForeground(NOTIFICATION_ID, buildNotification("Waiting for GPS signal"))
        val fine = ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        if (!fine && !coarse) {
            stopSelf()
            return START_NOT_STICKY
        }
        try {
            locationManager.requestLocationUpdates(LocationManager.GPS_PROVIDER, 500L, 0f, this)
            if (!locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER)) updateData(0f, 0f, false)
        } catch (_: SecurityException) {
            stopSelf()
            return START_NOT_STICKY
        } catch (_: IllegalArgumentException) {
            stopSelf()
            return START_NOT_STICKY
        }
        return START_STICKY
    }

    override fun onLocationChanged(location: Location) {
        val accuracy = if (location.hasAccuracy()) location.accuracy else -1f
        val speedKmh = if (location.hasSpeed()) (location.speed * 3.6f).coerceAtLeast(0f) else 0f
        previousLocation?.let { old ->
            val delta = old.distanceTo(location)
            if (delta in 0f..500f) totalDistanceM += delta
        }
        previousLocation = location
        maxSpeedKmh = maxOf(maxSpeedKmh, speedKmh)
        val prefs = getSharedPreferences(PREFS, MODE_PRIVATE)
        val elapsed = ((System.currentTimeMillis() - startedAt) / 1000L).toInt()
        prefs.edit().putFloat("speed", speedKmh).putFloat("max_speed", maxSpeedKmh)
            .putFloat("distance_km", totalDistanceM / 1000f).putFloat("accuracy", accuracy)
            .putInt("duration", elapsed).putBoolean("tracking", true).putBoolean("gps_fix", true).apply()
        val unit = prefs.getString("unit", "km/h") ?: "km/h"
        val shown = if (unit == "mph") speedKmh / 1.60934f else speedKmh
        val suffix = if (unit == "mph") "mph" else "km/h"
        getSystemService(NotificationManager::class.java).notify(NOTIFICATION_ID, buildNotification(String.format(Locale.getDefault(), "%.1f %s · GPS active", shown, suffix)))
    }

    private fun updateData(speed: Float, accuracy: Float, fix: Boolean) {
        getSharedPreferences(PREFS, MODE_PRIVATE).edit().putFloat("speed", speed).putFloat("accuracy", accuracy)
            .putBoolean("tracking", true).putBoolean("gps_fix", fix).apply()
    }

    private fun stopTracking() {
        try { locationManager.removeUpdates(this) } catch (_: Exception) { }
        getSharedPreferences(PREFS, MODE_PRIVATE).edit().putBoolean("tracking", false).putBoolean("gps_fix", false).putFloat("speed", 0f).apply()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        try { locationManager.removeUpdates(this) } catch (_: Exception) { }
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
    @Deprecated("Deprecated in Android API") override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}
    override fun onProviderEnabled(provider: String) {}
    override fun onProviderDisabled(provider: String) { updateData(0f, -1f, false) }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(CHANNEL_ID, "GPS speed tracking", NotificationManager.IMPORTANCE_LOW)
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    private fun buildNotification(text: String): Notification = NotificationCompat.Builder(this, CHANNEL_ID)
        .setContentTitle("GPS Speedometer").setContentText(text)
        .setSmallIcon(android.R.drawable.ic_menu_mylocation).setOngoing(true).setOnlyAlertOnce(true).build()

    companion object {
        const val ACTION_STOP = "com.tareqaziz.gpsspeedometer.STOP"
        const val PREFS = "gps_speedometer_state"
        private const val CHANNEL_ID = "gps_tracking_channel"
        private const val NOTIFICATION_ID = 1101
    }
}
