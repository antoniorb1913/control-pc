package io.github.antoniorb1913.controlpc.files

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow

internal object TransferBackgroundSession {
    private val _content = MutableStateFlow<TransferForegroundContent?>(null)
    val content: StateFlow<TransferForegroundContent?> = _content.asStateFlow()

    private val _cancelRequests = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val cancelRequests: SharedFlow<Unit> = _cancelRequests.asSharedFlow()

    fun publish(content: TransferForegroundContent?) {
        _content.value = content
    }

    fun requestCancelActiveTransfer() {
        _cancelRequests.tryEmit(Unit)
    }
}
