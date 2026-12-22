package io.github.antoniorb1913.controlpc.alerts

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

internal class AlertWatchBootReceiver : BroadcastReceiver() {
    override fun onReceive(
        context: Context,
        intent: Intent?,
    ) {
        val watchEnabled = AndroidAlertWatchStore(context).isEnabled()
        if (!AlertWatchRestartPolicy.shouldRestart(intent?.action, watchEnabled)) {
            return
        }

        AlertWatchController.ensureRunning(context)
    }
}
