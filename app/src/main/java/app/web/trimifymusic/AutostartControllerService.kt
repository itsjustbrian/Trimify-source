package app.web.trimifymusic

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class AutostartControllerService : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED && getServiceState(context) == ServiceState.STARTED) {
            actionOnService(context, Actions.START)
        }
    }
}