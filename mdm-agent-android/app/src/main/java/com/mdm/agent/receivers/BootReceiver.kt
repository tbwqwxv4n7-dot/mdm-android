package com.mdm.agent.receivers

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.mdm.agent.workers.CheckInWorker

/**
 * Receiver que é acionado quando o dispositivo é reiniciado.
 * Reagenda os workers de check-in e localização.
 */
class BootReceiver : BroadcastReceiver() {

    companion object {
        private const val TAG = "MDMBootReceiver"
    }

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED ||
            intent.action == "android.intent.action.QUICKBOOT_POWERON"
        ) {
            Log.i(TAG, "Dispositivo reiniciado - reagendando workers MDM")
            CheckInWorker.schedulePeriodicCheckIn(context)
        }
    }
}
