package com.trimifydev.trimify

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import timber.log.Timber

class Autostart : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED && getServiceState(context) == ServiceState.STARTED) {
            Intent(context, SpotifyControllerService::class.java).also {
                it.action = Actions.START.name
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    Timber.v("Starting the service in >=26 Mode")
                    context.startForegroundService(it)
                    return
                }
                Timber.v("Starting the service in < 26 Mode")
                context.startService(it)
            }
        }
    }
}