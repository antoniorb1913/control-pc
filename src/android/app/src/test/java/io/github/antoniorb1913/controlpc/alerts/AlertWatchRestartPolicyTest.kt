package io.github.antoniorb1913.controlpc.alerts

import android.content.Intent
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AlertWatchRestartPolicyTest {
    @Test
    fun restartsAfterBootWhenWatchIsEnabled() {
        assertTrue(AlertWatchRestartPolicy.shouldRestart(Intent.ACTION_BOOT_COMPLETED, watchEnabled = true))
    }

    @Test
    fun restartsAfterPackageReplacementWhenWatchIsEnabled() {
        assertTrue(AlertWatchRestartPolicy.shouldRestart(Intent.ACTION_MY_PACKAGE_REPLACED, watchEnabled = true))
    }

    @Test
    fun doesNotRestartWhenWatchIsDisabled() {
        assertFalse(AlertWatchRestartPolicy.shouldRestart(Intent.ACTION_BOOT_COMPLETED, watchEnabled = false))
    }

    @Test
    fun ignoresOtherBroadcastsAndMissingActions() {
        assertFalse(AlertWatchRestartPolicy.shouldRestart(Intent.ACTION_AIRPLANE_MODE_CHANGED, watchEnabled = true))
        assertFalse(AlertWatchRestartPolicy.shouldRestart(null, watchEnabled = true))
    }
}
