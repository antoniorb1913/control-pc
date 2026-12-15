package io.github.antoniorb1913.controlpc.telemetry

import com.google.protobuf.InvalidProtocolBufferException
import io.github.antoniorb1913.controlpc.AppContract
import io.github.antoniorb1913.controlpc.protocol.v1.ServerMessage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import okio.ByteString
import java.security.cert.CertificateException
import java.util.concurrent.atomic.AtomicBoolean
import javax.net.ssl.SSLHandshakeException
import javax.net.ssl.SSLPeerUnverifiedException
import kotlin.coroutines.resume

internal sealed interface TelemetryConnectionState {
    data object Stopped : TelemetryConnectionState

    data object Connecting : TelemetryConnectionState

    data class Connected(
        val serverName: String,
    ) : TelemetryConnectionState

    data class Reconnecting(
        val attempt: Int,
    ) : TelemetryConnectionState

    data object Unauthorized : TelemetryConnectionState

    data object Forbidden : TelemetryConnectionState

    data object SecureConnectionFailed : TelemetryConnectionState

    data object IncompatibleProtocol : TelemetryConnectionState
}

internal fun reconnectDelayMillis(failureCount: Int): Long {
    val exponent = (failureCount - 1).coerceIn(0, MAX_BACKOFF_EXPONENT)
    return (BASE_BACKOFF_MILLIS shl exponent).coerceAtMost(MAX_BACKOFF_MILLIS)
}

internal class TelemetryClient(
    private val client: OkHttpClient,
    host: String,
    port: Int,
    token: String,
) {
    private val messagesChannel = Channel<ServerMessage>(Channel.BUFFERED)
    private val stopped = AtomicBoolean(false)
    private var job: Job? = null

    // OkHttp 5 exige http/https en Request.url; con https el WebSocket se negocia como wss.
    private val request =
        Request
            .Builder()
            .url(
                "https://$host:$port"
                    .toHttpUrl()
                    .newBuilder()
                    .addPathSegments(AppContract.TELEMETRY_PATH.removePrefix("/"))
                    .build(),
            ).header("Authorization", "Bearer $token")
            .build()

    private val _connectionState =
        MutableStateFlow<TelemetryConnectionState>(
            TelemetryConnectionState.Stopped,
        )
    val connectionState: StateFlow<TelemetryConnectionState> = _connectionState.asStateFlow()

    val messages: Flow<ServerMessage> = messagesChannel.receiveAsFlow()

    fun start(scope: CoroutineScope) {
        if (job != null || stopped.get()) {
            return
        }

        _connectionState.value = TelemetryConnectionState.Connecting
        job =
            scope.launch {
                runReconnectLoop()
            }
    }

    fun stop() {
        stopped.set(true)
        job?.cancel()
        job = null
        _connectionState.value = TelemetryConnectionState.Stopped
    }

    private suspend fun runReconnectLoop() {
        var failures = 0

        while (currentCoroutineContext().isActive) {
            when (val outcome = connectOnce()) {
                is ConnectionOutcome.Fatal -> {
                    _connectionState.value = outcome.state
                    return
                }

                is ConnectionOutcome.Retryable -> {
                    failures = if (outcome.opened) 1 else failures + 1
                    _connectionState.value = TelemetryConnectionState.Reconnecting(failures)
                    delay(reconnectDelayMillis(failures))
                }
            }
        }
    }

    private suspend fun connectOnce(): ConnectionOutcome {
        return suspendCancellableCoroutine { continuation ->
            val finished = AtomicBoolean(false)
            val opened = AtomicBoolean(false)
            var socket: WebSocket? = null

            fun finish(outcome: ConnectionOutcome) {
                if (finished.compareAndSet(false, true)) {
                    continuation.resume(outcome)
                }
            }

            fun finishAndCancel(outcome: ConnectionOutcome) {
                if (finished.compareAndSet(false, true)) {
                    continuation.resume(outcome)
                    socket?.cancel()
                }
            }

            val listener =
                object : WebSocketListener() {
                    override fun onOpen(
                        webSocket: WebSocket,
                        response: Response,
                    ) {
                        if (stopped.get() || finished.get()) {
                            webSocket.cancel()
                            return
                        }

                        opened.set(true)
                    }

                    override fun onMessage(
                        webSocket: WebSocket,
                        bytes: ByteString,
                    ) {
                        if (stopped.get() || finished.get()) {
                            return
                        }

                        processBinaryMessage(bytes)
                    }

                    override fun onMessage(
                        webSocket: WebSocket,
                        text: String,
                    ) {
                        if (stopped.get() || finished.get()) {
                            return
                        }

                        finishAndCancel(
                            ConnectionOutcome.Fatal(
                                TelemetryConnectionState.IncompatibleProtocol,
                            ),
                        )
                    }

                    override fun onClosing(
                        webSocket: WebSocket,
                        code: Int,
                        reason: String,
                    ) {
                        if (stopped.get() || finished.get()) {
                            return
                        }

                        webSocket.close(NORMAL_CLOSURE, null)
                    }

                    override fun onClosed(
                        webSocket: WebSocket,
                        code: Int,
                        reason: String,
                    ) {
                        if (stopped.get() || finished.get()) {
                            return
                        }

                        finish(ConnectionOutcome.Retryable(opened = opened.get()))
                    }

                    override fun onFailure(
                        webSocket: WebSocket,
                        t: Throwable,
                        response: Response?,
                    ) {
                        if (stopped.get() || finished.get()) {
                            return
                        }

                        val outcome =
                            when {
                                response?.code == 401 ->
                                    ConnectionOutcome.Fatal(
                                        TelemetryConnectionState.Unauthorized,
                                    )

                                response?.code == 403 ->
                                    ConnectionOutcome.Fatal(
                                        TelemetryConnectionState.Forbidden,
                                    )

                                response?.code == 404 ->
                                    ConnectionOutcome.Fatal(
                                        TelemetryConnectionState.IncompatibleProtocol,
                                    )

                                isTlsFailure(t) ->
                                    ConnectionOutcome.Fatal(
                                        TelemetryConnectionState.SecureConnectionFailed,
                                    )

                                else -> ConnectionOutcome.Retryable(opened = opened.get())
                            }

                        finish(outcome)
                    }

                    private fun processBinaryMessage(bytes: ByteString) {
                        val message = parseMessage(bytes)

                        if (message == null) {
                            finishAndCancel(
                                ConnectionOutcome.Fatal(
                                    TelemetryConnectionState.IncompatibleProtocol,
                                ),
                            )
                            return
                        }

                        val invalidVersions =
                            if (message.payloadCase == ServerMessage.PayloadCase.HELLO) {
                                val hello = message.hello
                                hello.protocolVersion != AppContract.PROTOCOL_VERSION ||
                                    hello.apiVersion != AppContract.API_VERSION
                            } else {
                                false
                            }

                        if (invalidVersions) {
                            finishAndCancel(
                                ConnectionOutcome.Fatal(
                                    TelemetryConnectionState.IncompatibleProtocol,
                                ),
                            )
                            return
                        }

                        if (message.payloadCase == ServerMessage.PayloadCase.HELLO) {
                            _connectionState.value =
                                TelemetryConnectionState.Connected(
                                    message.hello.serverName,
                                )
                        }

                        if (!messagesChannel.trySend(message).isSuccess) {
                            finishAndCancel(ConnectionOutcome.Retryable(opened = opened.get()))
                        }
                    }

                    private fun parseMessage(bytes: ByteString): ServerMessage? =
                        try {
                            ServerMessage.parseFrom(bytes.toByteArray())
                        } catch (_: InvalidProtocolBufferException) {
                            null
                        }
                }

            val createdSocket = client.newWebSocket(request, listener)
            socket = createdSocket
            continuation.invokeOnCancellation {
                createdSocket.cancel()
            }
        }
    }

    private fun isTlsFailure(throwable: Throwable): Boolean =
        generateSequence(throwable) { it.cause }.any {
            it is SSLHandshakeException ||
                it is SSLPeerUnverifiedException ||
                it is CertificateException
        }

    private sealed interface ConnectionOutcome {
        data class Retryable(
            val opened: Boolean,
        ) : ConnectionOutcome

        data class Fatal(
            val state: TelemetryConnectionState,
        ) : ConnectionOutcome
    }

    private companion object {
        const val NORMAL_CLOSURE = 1000
    }
}

private const val BASE_BACKOFF_MILLIS = 1_000L
private const val MAX_BACKOFF_EXPONENT = 5
private const val MAX_BACKOFF_MILLIS = 30_000L
