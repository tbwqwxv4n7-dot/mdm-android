package com.mdm.agent.services

import android.app.admin.DevicePolicyManager
import android.content.Context
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.os.Vibrator
import android.os.VibratorManager
import android.util.Log
import com.mdm.agent.api.ApiClient
import com.mdm.agent.models.CommandResultRequest
import com.mdm.agent.models.PendingCommand
import com.mdm.agent.receivers.MDMDeviceAdminReceiver
import com.mdm.agent.utils.PreferencesManager
import com.google.gson.Gson
import kotlinx.coroutines.flow.first

/**
 * Executa comandos remotos recebidos do servidor MDM.
 * Suporta: lock, unlock, wipe, ring, locate, sync, show_message, update_inventory
 */
class CommandExecutor(private val context: Context) {

    companion object {
        private const val TAG = "MDMCommandExecutor"
    }

    private val devicePolicyManager = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
    private val componentName = MDMDeviceAdminReceiver.getComponentName(context)
    private val preferencesManager = PreferencesManager(context)
    private val gson = Gson()

    /**
     * Processa uma lista de comandos pendentes.
     */
    suspend fun executeCommands(commands: List<PendingCommand>) {
        for (command in commands) {
            try {
                Log.i(TAG, "Executando comando: ${command.type} (ID: ${command.id})")
                val result = executeCommand(command)
                reportResult(command.id, "completed", result)
            } catch (e: Exception) {
                Log.e(TAG, "Erro ao executar comando ${command.type}", e)
                reportResult(command.id, "failed", "Erro: ${e.message}")
            }
        }
    }

    private suspend fun executeCommand(command: PendingCommand): String {
        return when (command.type) {
            "lock" -> executeLock()
            "wipe" -> executeWipe()
            "ring" -> executeRing()
            "locate" -> executeLocate()
            "sync" -> executeSync()
            "show_message" -> executeShowMessage(command.payload)
            "update_inventory" -> executeUpdateInventory()
            "set_password_policy" -> executeSetPasswordPolicy(command.payload)
            "disable_camera" -> executeDisableCamera(command.payload)
            else -> "Comando não reconhecido: ${command.type}"
        }
    }

    /**
     * Bloqueia a tela do dispositivo.
     */
    private fun executeLock(): String {
        return if (devicePolicyManager.isAdminActive(componentName)) {
            devicePolicyManager.lockNow()
            "Dispositivo bloqueado com sucesso"
        } else {
            "Erro: Device Admin não está ativo"
        }
    }

    /**
     * Apaga todos os dados do dispositivo (factory reset).
     */
    private fun executeWipe(): String {
        return if (devicePolicyManager.isAdminActive(componentName)) {
            devicePolicyManager.wipeData(0)
            "Wipe iniciado"
        } else {
            "Erro: Device Admin não está ativo"
        }
    }

    /**
     * Faz o dispositivo tocar um alarme alto.
     */
    private fun executeRing(): String {
        try {
            // Aumenta volume ao máximo
            val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            val maxVolume = audioManager.getStreamMaxVolume(AudioManager.STREAM_ALARM)
            audioManager.setStreamVolume(AudioManager.STREAM_ALARM, maxVolume, 0)

            // Toca o alarme padrão
            val alarmUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
            val mediaPlayer = MediaPlayer.create(context, alarmUri)
            mediaPlayer?.apply {
                isLooping = false
                start()
                // Para após 30 segundos
                android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
                    stop()
                    release()
                }, 30_000)
            }

            // Vibra o dispositivo
            val vibrator = if (android.os.Build.VERSION.SDK_INT >= 31) {
                val vibratorManager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
                vibratorManager.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
            }
            val pattern = longArrayOf(0, 1000, 500, 1000, 500, 1000)
            @Suppress("DEPRECATION")
            vibrator.vibrate(pattern, -1)

            return "Alarme ativado por 30 segundos"
        } catch (e: Exception) {
            return "Erro ao tocar alarme: ${e.message}"
        }
    }

    /**
     * Solicita a localização atual do dispositivo.
     */
    private fun executeLocate(): String {
        // A localização é enviada pelo LocationService continuamente.
        // Este comando apenas confirma que o serviço está ativo.
        LocationService.start(context)
        return "Serviço de localização ativado"
    }

    /**
     * Força uma sincronização completa com o servidor.
     */
    private fun executeSync(): String {
        // O próximo check-in enviará todas as informações
        return "Sincronização agendada para o próximo check-in"
    }

    /**
     * Exibe uma mensagem na tela do dispositivo.
     */
    private fun executeShowMessage(payload: String?): String {
        val message = try {
            val data = gson.fromJson(payload, Map::class.java)
            data["message"]?.toString() ?: "Mensagem do administrador"
        } catch (_: Exception) {
            payload ?: "Mensagem do administrador"
        }

        // Mostra notificação com a mensagem
        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as android.app.NotificationManager
        val channelId = "mdm_messages"
        val channel = android.app.NotificationChannel(
            channelId, "Mensagens MDM", android.app.NotificationManager.IMPORTANCE_HIGH
        )
        notificationManager.createNotificationChannel(channel)

        val notification = android.app.Notification.Builder(context, channelId)
            .setContentTitle("Mensagem do Administrador")
            .setContentText(message)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setAutoCancel(true)
            .build()
        notificationManager.notify(2001, notification)

        return "Mensagem exibida: $message"
    }

    /**
     * Atualiza o inventário de apps instalados.
     */
    private fun executeUpdateInventory(): String {
        // O inventário será enviado no próximo check-in com includeApps=true
        return "Inventário de apps será atualizado no próximo check-in"
    }

    /**
     * Define política de senha no dispositivo.
     */
    private fun executeSetPasswordPolicy(payload: String?): String {
        if (!devicePolicyManager.isAdminActive(componentName)) {
            return "Erro: Device Admin não está ativo"
        }
        try {
            val data = gson.fromJson(payload, Map::class.java)
            val minLength = (data["minPasswordLength"] as? Double)?.toInt() ?: 6
            devicePolicyManager.setPasswordMinimumLength(componentName, minLength)
            return "Política de senha definida: mínimo $minLength caracteres"
        } catch (e: Exception) {
            return "Erro ao definir política: ${e.message}"
        }
    }

    /**
     * Ativa/desativa a câmera do dispositivo.
     */
    private fun executeDisableCamera(payload: String?): String {
        if (!devicePolicyManager.isAdminActive(componentName)) {
            return "Erro: Device Admin não está ativo"
        }
        try {
            val data = gson.fromJson(payload, Map::class.java)
            val disable = data["disableCamera"] as? Boolean ?: true
            devicePolicyManager.setCameraDisabled(componentName, disable)
            return if (disable) "Câmera desativada" else "Câmera reativada"
        } catch (e: Exception) {
            return "Erro ao configurar câmera: ${e.message}"
        }
    }

    /**
     * Reporta o resultado de um comando ao servidor.
     */
    private suspend fun reportResult(commandId: Int, status: String, result: String) {
        try {
            val deviceStatus = preferencesManager.deviceStatus.first()
            if (deviceStatus.token.isBlank()) return

            ApiClient.getService().sendCommandResult(
                token = "Bearer ${deviceStatus.token}",
                request = CommandResultRequest(
                    commandId = commandId,
                    deviceUid = deviceStatus.deviceUid,
                    status = status,
                    result = result,
                )
            )
            Log.i(TAG, "Resultado do comando $commandId reportado: $status")
        } catch (e: Exception) {
            Log.e(TAG, "Erro ao reportar resultado do comando $commandId", e)
        }
    }
}
