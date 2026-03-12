package com.mdm.agent.services

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.IBinder
import android.os.Looper
import android.util.Log
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationCompat
import com.google.android.gms.location.*
import com.mdm.agent.R
import com.mdm.agent.api.ApiClient
import com.mdm.agent.models.LocationUpdate
import com.mdm.agent.utils.PreferencesManager
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first

/**
 * Foreground Service para rastreamento de localização GPS em background.
 * Envia atualizações periódicas ao servidor MDM.
 */
class LocationService : Service() {

    companion object {
        private const val TAG = "MDMLocationService"
        private const val CHANNEL_ID = "mdm_location_channel"
        private const val NOTIFICATION_ID = 1001
        private const val LOCATION_INTERVAL = 60_000L // 1 minuto
        private const val FASTEST_INTERVAL = 30_000L  // 30 segundos

        fun start(context: Context) {
            val intent = Intent(context, LocationService::class.java)
            context.startForegroundService(intent)
        }

        fun stop(context: Context) {
            val intent = Intent(context, LocationService::class.java)
            context.stopService(intent)
        }
    }

    private lateinit var fusedLocationClient: FusedLocationProviderClient
    private lateinit var locationCallback: LocationCallback
    private lateinit var preferencesManager: PreferencesManager
    private val serviceScope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    override fun onCreate() {
        super.onCreate()
        preferencesManager = PreferencesManager(this)
        fusedLocationClient = LocationServices.getFusedLocationProviderClient(this)
        createNotificationChannel()
        startForeground(NOTIFICATION_ID, createNotification())
        startLocationUpdates()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        super.onDestroy()
        fusedLocationClient.removeLocationUpdates(locationCallback)
        serviceScope.cancel()
        Log.i(TAG, "Serviço de localização parado")
    }

    private fun createNotificationChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.notification_channel_name),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = getString(R.string.notification_channel_description)
        }
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(channel)
    }

    private fun createNotification(): Notification {
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle(getString(R.string.location_notification_title))
            .setContentText(getString(R.string.location_notification_text))
            .setSmallIcon(android.R.drawable.ic_menu_mylocation)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setOngoing(true)
            .build()
    }

    private fun startLocationUpdates() {
        val locationRequest = LocationRequest.Builder(Priority.PRIORITY_BALANCED_POWER_ACCURACY, LOCATION_INTERVAL)
            .setMinUpdateIntervalMillis(FASTEST_INTERVAL)
            .build()

        locationCallback = object : LocationCallback() {
            override fun onLocationResult(result: LocationResult) {
                result.lastLocation?.let { location ->
                    Log.d(TAG, "Localização: ${location.latitude}, ${location.longitude}")
                    sendLocationToServer(location.latitude.toString(), location.longitude.toString())
                }
            }
        }

        if (ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED) {
            fusedLocationClient.requestLocationUpdates(locationRequest, locationCallback, Looper.getMainLooper())
            Log.i(TAG, "Rastreamento de localização iniciado")
        } else {
            Log.w(TAG, "Permissão de localização não concedida")
            stopSelf()
        }
    }

    private fun sendLocationToServer(latitude: String, longitude: String) {
        serviceScope.launch {
            try {
                val status = preferencesManager.deviceStatus.first()
                if (!status.isEnrolled || status.token.isBlank()) return@launch

                val response = ApiClient.getService().updateLocation(
                    token = "Bearer ${status.token}",
                    request = LocationUpdate(
                        deviceUid = status.deviceUid,
                        latitude = latitude,
                        longitude = longitude,
                    )
                )
                if (response.isSuccessful) {
                    Log.d(TAG, "Localização enviada ao servidor")
                } else {
                    Log.w(TAG, "Falha ao enviar localização: ${response.code()}")
                }
            } catch (e: Exception) {
                Log.e(TAG, "Erro ao enviar localização", e)
            }
        }
    }
}
