package io.github.antoniorb1913.controlpc.ui

import io.github.antoniorb1913.controlpc.files.FilesUiState
import io.github.antoniorb1913.controlpc.files.TransferForegroundContent

internal class TransferForegroundNotifier(
    private val publishContent: (TransferForegroundContent?) -> Unit,
    private val startService: () -> Boolean,
    private val stopService: () -> Unit,
) {
    private var running = false
    private var sawContent = false

    fun onState(state: FilesUiState) {
        val content = state.transferForegroundContent()
        publishContent(content)
        if (content != null) {
            if (!running && !sawContent) {
                running = startService()
            }
            sawContent = true
            return
        }

        sawContent = false
        if (running) {
            stopService()
            running = false
        }
    }

    fun stop() {
        publishContent(null)
        sawContent = false
        if (running) {
            stopService()
            running = false
        }
    }
}
