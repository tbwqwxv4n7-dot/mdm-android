package com.mdm.agent.utils

import android.annotation.SuppressLint
import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.wifi.WifiManager
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.provider.Settings
import android.telephony.TelephonyManager
import com.mdm.agent.models.AppInfo
import com.mdm.agent.models.CheckInRequest
import java.net.Inet4Address
import java.net.NetworkInterface

/**
 * Coleta informações do dispositivo Android para envio ao servidor MDM.
 */
object DeviceInfoCollector {

    /**
     * Gera um UID único e persistente para o dispositivo.
     */
    @SuppressLint("HardwareIds")
    fun getDeviceUid(context: Context): String {
        return Settings.Secure.getString(context.contentResolver, Settings.Secure.ANDROID_ID)
            ?: "unknown-${Build.SERIAL}"
    }

    /**
     * Retorna o nome do dispositivo (modelo legível).
     */
    fun getDeviceName(): String {
        val manufacturer = Build.MANUFACTURER.replaceFirstChar { it.uppercase() }
        val model = Build.MODEL
        return if (model.startsWith(manufacturer, ignoreCase = true)) model
        else "$manufacturer $model"
    }

    /**
     * Retorna o nível de bateria (0-100).
     */
    fun getBatteryLevel(context: Context): Int {
        val batteryIntent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
        return if (level >= 0 && scale > 0) (level * 100 / scale) else -1
    }

    /**
     * Retorna o armazenamento total em bytes.
     */
    fun getStorageTotal(): Long {
        val stat = StatFs(Environment.getDataDirectory().path)
        return stat.blockSizeLong * stat.blockCountLong
    }

    /**
     * Retorna o armazenamento livre em bytes.
     */
    fun getStorageFree(): Long {
        val stat = StatFs(Environment.getDataDirectory().path)
        return stat.blockSizeLong * stat.availableBlocksLong
    }

    /**
     * Retorna a RAM total em bytes.
     */
    fun getRamTotal(context: Context): Long {
        val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        activityManager.getMemoryInfo(memInfo)
        return memInfo.totalMem
    }

    /**
     * Retorna a RAM livre em bytes.
     */
    fun getRamFree(context: Context): Long {
        val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        activityManager.getMemoryInfo(memInfo)
        return memInfo.availMem
    }

    /**
     * Retorna o endereço IP local do dispositivo.
     */
    fun getIpAddress(): String? {
        try {
            val interfaces = NetworkInterface.getNetworkInterfaces()
            while (interfaces.hasMoreElements()) {
                val networkInterface = interfaces.nextElement()
                val addresses = networkInterface.inetAddresses
                while (addresses.hasMoreElements()) {
                    val address = addresses.nextElement()
                    if (!address.isLoopbackAddress && address is Inet4Address) {
                        return address.hostAddress
                    }
                }
            }
        } catch (_: Exception) {}
        return null
    }

    /**
     * Retorna o endereço MAC do WiFi.
     */
    @SuppressLint("HardwareIds")
    fun getMacAddress(context: Context): String? {
        try {
            val wifiManager = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
            @Suppress("DEPRECATION")
            val wifiInfo = wifiManager.connectionInfo
            return wifiInfo?.macAddress?.takeIf { it != "02:00:00:00:00:00" }
        } catch (_: Exception) {}
        return null
    }

    /**
     * Retorna o SSID da rede WiFi conectada.
     */
    @SuppressLint("MissingPermission")
    fun getWifiSsid(context: Context): String? {
        try {
            val wifiManager = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
            @Suppress("DEPRECATION")
            val wifiInfo = wifiManager.connectionInfo
            val ssid = wifiInfo?.ssid?.replace("\"", "")
            return ssid?.takeIf { it != "<unknown ssid>" }
        } catch (_: Exception) {}
        return null
    }

    /**
     * Retorna o IMEI do dispositivo (requer permissão READ_PHONE_STATE).
     */
    @SuppressLint("HardwareIds", "MissingPermission")
    fun getImei(context: Context): String? {
        return try {
            val telephonyManager = context.getSystemService(Context.TELEPHONY_SERVICE) as TelephonyManager
            @Suppress("DEPRECATION")
            telephonyManager.imei
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Retorna o número de telefone do dispositivo.
     */
    @SuppressLint("HardwareIds", "MissingPermission")
    fun getPhoneNumber(context: Context): String? {
        return try {
            val telephonyManager = context.getSystemService(Context.TELEPHONY_SERVICE) as TelephonyManager
            @Suppress("DEPRECATION")
            telephonyManager.line1Number?.takeIf { it.isNotBlank() }
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Retorna o número de série do dispositivo.
     */
    @SuppressLint("HardwareIds")
    fun getSerialNumber(): String? {
        return try {
            @Suppress("DEPRECATION")
            Build.SERIAL.takeIf { it != Build.UNKNOWN }
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Lista todos os aplicativos instalados no dispositivo.
     */
    fun getInstalledApps(context: Context, includeSystem: Boolean = false): List<AppInfo> {
        val pm = context.packageManager
        val packages = pm.getInstalledPackages(PackageManager.GET_META_DATA)
        return packages.mapNotNull { pkg ->
            val isSystem = (pkg.applicationInfo?.flags?.and(ApplicationInfo.FLAG_SYSTEM) ?: 0) != 0
            if (!includeSystem && isSystem) return@mapNotNull null

            AppInfo(
                packageName = pkg.packageName,
                appName = pkg.applicationInfo?.loadLabel(pm)?.toString() ?: pkg.packageName,
                version = pkg.versionName ?: "unknown",
                isSystemApp = isSystem,
            )
        }.sortedBy { it.appName.lowercase() }
    }

    /**
     * Monta o request de check-in completo com todas as informações do dispositivo.
     */
    fun buildCheckInRequest(
        context: Context,
        deviceUid: String,
        latitude: String? = null,
        longitude: String? = null,
        includeApps: Boolean = true,
    ): CheckInRequest {
        return CheckInRequest(
            deviceUid = deviceUid,
            status = "online",
            batteryLevel = getBatteryLevel(context),
            storageTotal = getStorageTotal(),
            storageFree = getStorageFree(),
            ramTotal = getRamTotal(context),
            ramFree = getRamFree(context),
            ipAddress = getIpAddress(),
            macAddress = getMacAddress(context),
            wifiSsid = getWifiSsid(context),
            latitude = latitude,
            longitude = longitude,
            apps = if (includeApps) getInstalledApps(context, includeSystem = true) else null,
        )
    }
}
