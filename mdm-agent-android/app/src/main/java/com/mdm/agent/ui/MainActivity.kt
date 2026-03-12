package com.mdm.agent.ui

import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import com.mdm.agent.receivers.MDMDeviceAdminReceiver
import com.mdm.agent.ui.screens.DashboardScreen
import com.mdm.agent.ui.screens.EnrollmentScreen
import com.mdm.agent.ui.theme.MDMAgentTheme

/**
 * Activity principal do MDM Agent.
 * Exibe a tela de enrollment ou o dashboard conforme o estado.
 */
class MainActivity : ComponentActivity() {

    private val deviceAdminLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == RESULT_OK) {
            Toast.makeText(this, "Administrador do dispositivo ativado", Toast.LENGTH_SHORT).show()
        } else {
            Toast.makeText(this, "Permissão de administrador negada", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {
            MDMAgentTheme {
                val viewModel: MainViewModel = viewModel()
                val uiState by viewModel.uiState.collectAsState()

                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = androidx.compose.material3.MaterialTheme.colorScheme.background,
                ) {
                    if (uiState.isEnrolled) {
                        DashboardScreen(
                            uiState = uiState,
                            onCheckIn = { viewModel.manualCheckIn() },
                            onToggleLocation = { enabled -> viewModel.toggleLocation(enabled) },
                            onUnenroll = { viewModel.unenroll() },
                            onClearMessages = { viewModel.clearMessages() },
                        )
                    } else {
                        EnrollmentScreen(
                            uiState = uiState,
                            onEnroll = { serverUrl, deviceName ->
                                // Solicita Device Admin antes do enrollment
                                requestDeviceAdmin()
                                viewModel.enrollDevice(serverUrl, deviceName)
                            },
                            onTestConnection = { serverUrl -> viewModel.testConnection(serverUrl) },
                            onClearMessages = { viewModel.clearMessages() },
                        )
                    }
                }
            }
        }
    }

    /**
     * Solicita ativação do Device Admin.
     */
    private fun requestDeviceAdmin() {
        val componentName = ComponentName(this, MDMDeviceAdminReceiver::class.java)
        val dpm = getSystemService(DEVICE_POLICY_SERVICE) as DevicePolicyManager

        if (!dpm.isAdminActive(componentName)) {
            val intent = Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN).apply {
                putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, componentName)
                putExtra(
                    DevicePolicyManager.EXTRA_ADD_EXPLANATION,
                    "O MDM Agent precisa de permissões de administrador para gerenciar este dispositivo remotamente."
                )
            }
            deviceAdminLauncher.launch(intent)
        }
    }
}
