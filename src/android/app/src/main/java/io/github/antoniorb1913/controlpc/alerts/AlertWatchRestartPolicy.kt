package io.github.antoniorb1913.controlpc.alerts

import android.content.Intent

internal object AlertWatchRestartPolicy {
    fun shouldRestart(
        action: String?,
        watchEnabled: Boolean,
    ): Boolean =
        watchEnabled &&
            (
                action == Intent.ACTION_BOOT_COMPLETED ||
                    action == Intent.ACTION_MY_PACKAGE_REPLACED
            )
}
