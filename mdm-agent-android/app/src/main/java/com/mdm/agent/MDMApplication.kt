package com.mdm.agent

import android.app.Application
import android.util.Log
import androidx.work.Configuration
import androidx.work.WorkManager

/**
 * Application class do MDM Agent.
 * Inicializa WorkManager e configurações globais.
 */
class MDMApplication : Application(), Configuration.Provider {

    companion object {
        private const val TAG = "MDMApplication"
    }

    override fun onCreate() {
        super.onCreate()
        Log.i(TAG, "MDM Agent iniciado")

        // Inicializa WorkManager com configuração customizada
        WorkManager.initialize(this, workManagerConfiguration)
    }

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setMinimumLoggingLevel(if (BuildConfig.DEBUG) Log.DEBUG else Log.INFO)
            .build()
}
