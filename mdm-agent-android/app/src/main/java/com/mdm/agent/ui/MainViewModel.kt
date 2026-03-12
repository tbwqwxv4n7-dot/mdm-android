package com.mdm.agent.ui

import android.app.Application
import android.app.admin.DevicePolicyManager
import android.content.Context
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.mdm.agent.api.ApiClient
import com.mdm.agent.models.*
import com.mdm.agent.receivers.MDMDeviceAdminReceiver
import com.mdm.agent.services.LocationService
import com.mdm.agent.utils.DeviceInfoCollector
import com.mdm.agent.utils.PreferencesManager
import com.mdm.agent.workers.CheckInWorker
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

data class UiState(
    val isLoading: Boolean = false,
    val isEnrolled: Boolean = false,
    val deviceUid: String = "",
    val deviceName: String = "",
    val serverUrl: String = "",
    val isDeviceAdmin: Boolean = false,
    val isLocationEnabled: Boolean = false,
    val lastCheckIn: Long = 0,
    val enrolledAt: Long = 0,
    val batteryLevel: Int = -1,
    val storageTotal: Long = 0,
    val storageFree: Long = 0,
    val ramTotal: Long = 0,
    val ramFree: Long = 0,
    val installedApps: Int = 0,
    val errorMessage: String? = null,
    val successMessage: String? = null,
    val serverReachable: Boolean? = null,
)

class MainViewModel(application: Application) : AndroidViewModel(application) {

    companion object {
        private const val TAG = "MDMViewModel"
    }

    private val context = application.applicationContext
    private val preferencesManager = PreferencesManager(context)

    private val _uiState = MutableStateFlow(UiState())
    val uiState: StateFlow<UiState> = _uiState.asStateFlow()

    init {
        loadDeviceStatus()
        collectDeviceInfo()
    }

    private fun loadDeviceStatus() {
        viewModelScope.launch {
            preferencesManager.deviceStatus.collect { status ->
                val dpm = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
                val isAdmin = dpm.isAdminActive(MDMDeviceAdminReceiver.getComponentName(context))

                _uiState.update {
                    it.copy(
                        isEnrolled = status.isEnrolled,
                        deviceUid = status.deviceUid,
                        serverUrl = status.serverUrl,
                        isDeviceAdmin = isAdmin,
                        isLocationEnabled = status.isLocationEnabled,
                        lastCheckIn = status.lastCheckIn,
                        enrolledAt = status.enrolledAt,
                    )
                }
            }
        }
    }

    private fun collectDeviceInfo() {
        _uiState.update {
            it.copy(
                deviceName = DeviceInfoCollector.getDeviceName(),
                batteryLevel = DeviceInfoCollector.getBatteryLevel(context),
                storageTotal = DeviceInfoCollector.getStorageTotal(),
                storageFree = DeviceInfoCollector.getStorageFree(),
                ramTotal = DeviceInfoCollector.getRamTotal(context),
                ramFree = DeviceInfoCollector.getRamFree(context),
                installedApps = DeviceInfoCollector.getInstalledApps(context, includeSystem = false).size,
            )
        }
    }

    /**
     * Registra o dispositivo no servidor MDM.
     */
    fun enrollDevice(serverUrl: String, deviceName: String?) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }

            try {
                // Atualiza URL do servidor
                val url = serverUrl.trim().removeSuffix("/")
                ApiClient.updateBaseUrl(url)

                // Verifica se o servidor está acessível
                val pingResponse = ApiClient.getService().ping()
                if (!pingResponse.isSuccessful) {
                    _uiState.update { it.copy(isLoading = false, errorMessage = "Servidor não acessível (HTTP ${pingResponse.code()})") }
                    return@launch
                }

                val deviceUid = DeviceInfoCollector.getDeviceUid(context)

                val request = EnrollmentRequest(
                    deviceUid = deviceUid,
                    name = deviceName ?: DeviceInfoCollector.getDeviceName(),
                    manufacturer = android.os.Build.MANUFACTURER,
                    model = android.os.Build.MODEL,
                    osVersion = android.os.Build.VERSION.RELEASE,
                    serialNumber = DeviceInfoCollector.getSerialNumber(),
                    imei = DeviceInfoCollector.getImei(context),
                    phoneNumber = DeviceInfoCollector.getPhoneNumber(context),
                )

                val response = ApiClient.getService().enrollDevice(request)

                if (response.isSuccessful && response.body()?.success == true) {
                    val body = response.body()!!
                    preferencesManager.saveEnrollment(
                        deviceUid = deviceUid,
                        deviceId = body.deviceId ?: 0,
                        token = body.token ?: "",
                        serverUrl = url,
                    )

                    // Agenda check-in periódico
                    CheckInWorker.schedulePeriodicCheckIn(context)

                    // Executa check-in imediato
                    CheckInWorker.executeNow(context)

                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            isEnrolled = true,
                            deviceUid = deviceUid,
                            serverUrl = url,
                            successMessage = "Dispositivo registrado com sucesso!",
                        )
                    }
                    Log.i(TAG, "Enrollment bem-sucedido: $deviceUid")
                } else {
                    val errorMsg = response.body()?.message ?: "Erro ao registrar dispositivo"
                    _uiState.update { it.copy(isLoading = false, errorMessage = errorMsg) }
                }
            } catch (e: Exception) {
                Log.e(TAG, "Erro no enrollment", e)
                _uiState.update { it.copy(isLoading = false, errorMessage = "Erro de conexão: ${e.message}") }
            }
        }
    }

    /**
     * Executa um check-in manual.
     */
    fun manualCheckIn() {
        CheckInWorker.executeNow(context)
        _uiState.update { it.copy(successMessage = "Check-in agendado") }
    }

    /**
     * Testa a conexão com o servidor.
     */
    fun testConnection(serverUrl: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, serverReachable = null) }
            try {
                val url = serverUrl.trim().removeSuffix("/")
                ApiClient.updateBaseUrl(url)
                val response = ApiClient.getService().ping()
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        serverReachable = response.isSuccessful,
                        successMessage = if (response.isSuccessful) "Servidor acessível!" else null,
                        errorMessage = if (!response.isSuccessful) "Servidor não acessível" else null,
                    )
                }
            } catch (e: Exception) {
                _uiState.update { it.copy(isLoading = false, serverReachable = false, errorMessage = "Erro: ${e.message}") }
            }
        }
    }

    /**
     * Ativa/desativa o serviço de localização.
     */
    fun toggleLocation(enabled: Boolean) {
        viewModelScope.launch {
            if (enabled) {
                LocationService.start(context)
            } else {
                LocationService.stop(context)
            }
            preferencesManager.setLocationEnabled(enabled)
            _uiState.update { it.copy(isLocationEnabled = enabled) }
        }
    }

    /**
     * Remove o registro do dispositivo.
     */
    fun unenroll() {
        viewModelScope.launch {
            CheckInWorker.cancelPeriodicCheckIn(context)
            LocationService.stop(context)
            preferencesManager.clearAll()
            _uiState.update { UiState(deviceName = DeviceInfoCollector.getDeviceName()) }
            collectDeviceInfo()
        }
    }

    fun clearMessages() {
        _uiState.update { it.copy(errorMessage = null, successMessage = null) }
    }
}
