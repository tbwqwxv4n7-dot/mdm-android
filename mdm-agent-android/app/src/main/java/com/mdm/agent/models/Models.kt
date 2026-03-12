package com.mdm.agent.models

import com.google.gson.annotations.SerializedName

// ─── Enrollment ─────────────────────────────────────────

data class EnrollmentRequest(
    @SerializedName("deviceUid") val deviceUid: String,
    @SerializedName("name") val name: String?,
    @SerializedName("manufacturer") val manufacturer: String,
    @SerializedName("model") val model: String,
    @SerializedName("osVersion") val osVersion: String,
    @SerializedName("serialNumber") val serialNumber: String?,
    @SerializedName("imei") val imei: String?,
    @SerializedName("phoneNumber") val phoneNumber: String?,
)

data class EnrollmentResponse(
    @SerializedName("success") val success: Boolean,
    @SerializedName("deviceId") val deviceId: Int?,
    @SerializedName("token") val token: String?,
    @SerializedName("message") val message: String?,
)

// ─── Check-in ───────────────────────────────────────────

data class CheckInRequest(
    @SerializedName("deviceUid") val deviceUid: String,
    @SerializedName("status") val status: String = "online",
    @SerializedName("batteryLevel") val batteryLevel: Int?,
    @SerializedName("storageTotal") val storageTotal: Long?,
    @SerializedName("storageFree") val storageFree: Long?,
    @SerializedName("ramTotal") val ramTotal: Long?,
    @SerializedName("ramFree") val ramFree: Long?,
    @SerializedName("ipAddress") val ipAddress: String?,
    @SerializedName("macAddress") val macAddress: String?,
    @SerializedName("wifiSsid") val wifiSsid: String?,
    @SerializedName("latitude") val latitude: String?,
    @SerializedName("longitude") val longitude: String?,
    @SerializedName("apps") val apps: List<AppInfo>?,
)

data class CheckInResponse(
    @SerializedName("success") val success: Boolean,
    @SerializedName("commands") val commands: List<PendingCommand>?,
    @SerializedName("policies") val policies: List<PolicyInfo>?,
)

// ─── Commands ───────────────────────────────────────────

data class PendingCommand(
    @SerializedName("id") val id: Int,
    @SerializedName("type") val type: String,
    @SerializedName("payload") val payload: String?,
    @SerializedName("createdAt") val createdAt: String?,
)

data class CommandResultRequest(
    @SerializedName("commandId") val commandId: Int,
    @SerializedName("deviceUid") val deviceUid: String,
    @SerializedName("status") val status: String,
    @SerializedName("result") val result: String?,
)

data class CommandResultResponse(
    @SerializedName("success") val success: Boolean,
)

// ─── Apps ────────────────────────────────────────────────

data class AppInfo(
    @SerializedName("packageName") val packageName: String,
    @SerializedName("appName") val appName: String,
    @SerializedName("version") val version: String,
    @SerializedName("isSystemApp") val isSystemApp: Boolean,
)

// ─── Location ───────────────────────────────────────────

data class LocationUpdate(
    @SerializedName("deviceUid") val deviceUid: String,
    @SerializedName("latitude") val latitude: String,
    @SerializedName("longitude") val longitude: String,
)

data class LocationResponse(
    @SerializedName("success") val success: Boolean,
)

// ─── Policies ───────────────────────────────────────────

data class PolicyInfo(
    @SerializedName("id") val id: Int,
    @SerializedName("name") val name: String,
    @SerializedName("type") val type: String,
    @SerializedName("settings") val settings: Map<String, Any>?,
    @SerializedName("priority") val priority: Int,
)

// ─── Device Status ──────────────────────────────────────

data class DeviceStatus(
    val isEnrolled: Boolean = false,
    val deviceUid: String = "",
    val deviceId: Int = 0,
    val token: String = "",
    val serverUrl: String = "",
    val isDeviceAdmin: Boolean = false,
    val isLocationEnabled: Boolean = false,
    val lastCheckIn: Long = 0,
    val enrolledAt: Long = 0,
)

// ─── tRPC Wrapper ───────────────────────────────────────

data class TrpcResponse<T>(
    @SerializedName("result") val result: TrpcResult<T>?,
)

data class TrpcResult<T>(
    @SerializedName("data") val data: T?,
)

data class TrpcMutationInput<T>(
    @SerializedName("json") val json: T,
)
