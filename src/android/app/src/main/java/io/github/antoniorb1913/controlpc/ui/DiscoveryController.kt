package io.github.antoniorb1913.controlpc.ui

import android.content.Context
import io.github.antoniorb1913.controlpc.discovery.DiscoveredPc
import io.github.antoniorb1913.controlpc.discovery.PcDiscovery

internal class DiscoveryController(
    private val context: Context,
    private val onUpdate: (List<DiscoveredPc>, Boolean) -> Unit,
) {
    private var discovery: PcDiscovery? = null

    fun start() {
        if (discovery != null) {
            return
        }

        val newDiscovery =
            PcDiscovery(
                context = context,
                onServicesChanged = { services ->
                    onUpdate(services, false)
                },
                onError = {
                    onUpdate(emptyList(), true)
                    discovery = null
                },
            )
        discovery = newDiscovery
        newDiscovery.start()
    }

    fun refresh() {
        stop()
        start()
    }

    fun stop() {
        val current = discovery
        discovery = null
        current?.stop()
        onUpdate(emptyList(), false)
    }
}
