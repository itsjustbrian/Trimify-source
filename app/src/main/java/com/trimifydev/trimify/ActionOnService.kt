package com.trimifydev.trimify

import android.content.Context
import android.content.Intent
import android.os.Build
import timber.log.Timber

fun actionOnService(context: Context, action: Actions) {
    if (getServiceState(context) == ServiceState.STOPPED && action == Actions.STOP) return
    Intent(context, SpotifyControllerService::class.java).also {
        it.action = action.name
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Timber.v("Starting the service in >=26 Mode")
            context.startForegroundService(it)
            return
        }
        Timber.v("Starting the service in < 26 Mode")
        context.startService(it)
    }
}