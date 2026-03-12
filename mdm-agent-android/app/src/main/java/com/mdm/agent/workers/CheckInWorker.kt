package com.mdm.agent.workers

import android.content.Context
import android.util.Log
import androidx.work.*
import com.mdm.agent.api.ApiClient
import com.mdm.agent.services.CommandExecutor
import com.mdm.agent.utils.DeviceInfoCollector
import com.mdm.agent.utils.PreferencesManager
import kotlinx.coroutines.flow.first
import java.util.concurrent.TimeUnit

/**
 * Worker que executa check-in periódico com o servidor MDM.
 * Envia informações do dispositivo e recebe comandos pendentes.
 */
class CheckInWorker(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params) {

    companion object {
        private const val TAG = "MDMCheckInWorker"
        private const val WORK_NAME = "mdm_periodic_checkin"
        private const val CHECK_IN_INTERVAL_MINUTES = 15L

        /**
         * Agenda o check-in periódico.
         */
        fun schedulePeriodicCheckIn(context: Context) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()

            val request = PeriodicWorkRequestBuilder<CheckInWorker>(
                CHECK_IN_INTERVAL_MINUTES, TimeUnit.MINUTES
            )
                .setConstraints(constraints)
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 5, TimeUnit.MINUTES)
                .build()

            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request,
            )
            Log.i(TAG, "Check-in periódico agendado a cada $CHECK_IN_INTERVAL_MINUTES minutos")
        }

        /**
         * Executa um check-in imediato (one-time).
         */
        fun executeNow(context: Context) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()

            val request = OneTimeWorkRequestBuilder<CheckInWorker>()
                .setConstraints(constraints)
                .build()

            WorkManager.getInstance(context).enqueue(request)
            Log.i(TAG, "Check-in imediato agendado")
        }

        /**
         * Cancela o check-in periódico.
         */
        fun cancelPeriodicCheckIn(context: Context) {
            WorkManager.getInstance(context).cancelUniqueWork(WORK_NAME)
            Log.i(TAG, "Check-in periódico cancelado")
        }
    }

    override suspend fun doWork(): Result {
        val preferencesManager = PreferencesManager(applicationContext)
        val status = preferencesManager.deviceStatus.first()

        if (!status.isEnrolled || status.token.isBlank()) {
            Log.w(TAG, "Dispositivo não registrado, pulando check-in")
            return Result.success()
        }

        return try {
            Log.i(TAG, "Iniciando check-in...")

            // Coleta informações do dispositivo
            val checkInRequest = DeviceInfoCollector.buildCheckInRequest(
                context = applicationContext,
                deviceUid = status.deviceUid,
                includeApps = true,
            )

            // Envia check-in ao servidor
            val response = ApiClient.getService().checkIn(
                token = "Bearer ${status.token}",
                request = checkInRequest,
            )

            if (response.isSuccessful) {
                val body = response.body()
                preferencesManager.updateLastCheckIn()
                Log.i(TAG, "Check-in realizado com sucesso")

                // Processa comandos pendentes
                body?.commands?.let { commands ->
                    if (commands.isNotEmpty()) {
                        Log.i(TAG, "Recebidos ${commands.size} comandos pendentes")
                        val executor = CommandExecutor(applicationContext)
                        executor.executeCommands(commands)
                    }
                }

                Result.success()
            } else {
                Log.w(TAG, "Check-in falhou: HTTP ${response.code()}")
                Result.retry()
            }
        } catch (e: Exception) {
            Log.e(TAG, "Erro no check-in", e)
            Result.retry()
        }
    }
}
