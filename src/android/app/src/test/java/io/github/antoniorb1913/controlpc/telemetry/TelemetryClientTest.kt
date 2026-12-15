package io.github.antoniorb1913.controlpc.telemetry

import io.github.antoniorb1913.controlpc.createTestCertificate
import io.github.antoniorb1913.controlpc.network.AgentTls
import io.github.antoniorb1913.controlpc.network.sha256Fingerprint
import io.github.antoniorb1913.controlpc.protocol.v1.Hello
import io.github.antoniorb1913.controlpc.protocol.v1.SensorDescriptor
import io.github.antoniorb1913.controlpc.protocol.v1.ServerMessage
import io.github.antoniorb1913.controlpc.protocol.v1.Snapshot
import io.github.antoniorb1913.controlpc.protocol.v1.TelemetryAvailability
import io.github.antoniorb1913.controlpc.protocol.v1.TelemetryStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import okhttp3.OkHttpClient
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.tls.HandshakeCertificates
import okio.ByteString.Companion.toByteString
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.net.InetAddress
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.TimeUnit

class TelemetryClientTest {
    private lateinit var server: MockWebServer
    private lateinit var scope: CoroutineScope
    private lateinit var client: OkHttpClient

    @Before
    fun setUp() {
        val certificate = createTestCertificate()
        val serverCertificates =
            HandshakeCertificates
                .Builder()
                .heldCertificate(certificate)
                .build()
        server = MockWebServer()
        server.useHttps(serverCertificates.sslSocketFactory(), false)
        server.start(InetAddress.getByName(LOOPBACK), 0)
        client = AgentTls.createWebSocketClient(sha256Fingerprint(certificate.certificate))
        scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    }

    @After
    fun tearDown() {
        scope.cancel()
        server.shutdown()
    }

    @Test
    fun receivesHelloSnapshotAndSendsAuthorizationHeader() =
        runBlocking {
            server.enqueue(
                upgradeWith(
                    helloMessage(protocolVersion = "1"),
                    snapshotMessage(),
                ),
            )
            val telemetry = telemetryClient()
            val states = CopyOnWriteArrayList<TelemetryConnectionState>()
            val messages = CopyOnWriteArrayList<ServerMessage>()
            startCollectors(telemetry, states, messages)

            telemetry.start(scope)
            awaitCondition {
                states.any { it is TelemetryConnectionState.Connected } &&
                    messages.size >= MESSAGE_COUNT
            }

            val request = server.takeRequest(REQUEST_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            assertEquals("GET", request?.method)
            assertEquals("/api/v1/telemetry", request?.path)
            assertEquals("Bearer $TOKEN", request?.getHeader("Authorization"))
            assertEquals(ServerMessage.PayloadCase.HELLO, messages[0].payloadCase)
            assertEquals(ServerMessage.PayloadCase.SNAPSHOT, messages[1].payloadCase)
            assertEquals(1, messages[1].snapshot.sensorsCount)
            telemetry.stop()
        }

    @Test
    fun rejectsIncompatibleHelloVersion() =
        runBlocking {
            server.enqueue(upgradeWith(helloMessage(protocolVersion = "2")))
            val telemetry = telemetryClient()
            val states = CopyOnWriteArrayList<TelemetryConnectionState>()
            val messages = CopyOnWriteArrayList<ServerMessage>()
            startCollectors(telemetry, states, messages)

            telemetry.start(scope)
            awaitCondition {
                states.any { it == TelemetryConnectionState.IncompatibleProtocol }
            }

            assertTrue(messages.isEmpty())
            telemetry.stop()
        }

    @Test
    fun mapsUnauthorizedHandshake() =
        runBlocking {
            server.enqueue(MockResponse().setResponseCode(401))
            val telemetry = telemetryClient()
            val states = CopyOnWriteArrayList<TelemetryConnectionState>()
            val messages = CopyOnWriteArrayList<ServerMessage>()
            startCollectors(telemetry, states, messages)

            telemetry.start(scope)
            awaitCondition {
                states.any { it == TelemetryConnectionState.Unauthorized }
            }

            telemetry.stop()
        }

    @Test
    fun reconnectsAfterServerClosesConnection() =
        runBlocking {
            server.enqueue(upgradeWith())
            server.enqueue(upgradeWith(helloMessage(protocolVersion = "1")))
            val telemetry = telemetryClient()
            val states = CopyOnWriteArrayList<TelemetryConnectionState>()
            val messages = CopyOnWriteArrayList<ServerMessage>()
            startCollectors(telemetry, states, messages)

            telemetry.start(scope)
            awaitCondition {
                states.any { it is TelemetryConnectionState.Reconnecting } &&
                    states.any { it is TelemetryConnectionState.Connected } &&
                    messages.isNotEmpty()
            }

            assertEquals(ServerMessage.PayloadCase.HELLO, messages.first().payloadCase)
            assertTrue(server.requestCount >= RECONNECT_REQUEST_COUNT)
            telemetry.stop()
        }

    private fun telemetryClient(): TelemetryClient = TelemetryClient(client, LOOPBACK, server.port, TOKEN)

    private fun startCollectors(
        telemetry: TelemetryClient,
        states: MutableList<TelemetryConnectionState>,
        messages: MutableList<ServerMessage>,
    ) {
        scope.launch {
            telemetry.connectionState.collect { states.add(it) }
        }
        scope.launch {
            telemetry.messages.collect { messages.add(it) }
        }
    }

    private suspend fun awaitCondition(condition: () -> Boolean) {
        withTimeout(TIMEOUT_SECONDS) {
            while (!condition()) {
                delay(POLL_INTERVAL_MILLIS)
            }
        }
    }

    private fun upgradeWith(vararg messages: ByteArray): MockResponse {
        val listener =
            object : WebSocketListener() {
                override fun onOpen(
                    webSocket: WebSocket,
                    response: Response,
                ) {
                    messages.forEach { message ->
                        webSocket.send(message.toByteString())
                    }

                    if (messages.isEmpty()) {
                        webSocket.close(NORMAL_CLOSURE, "fin")
                    }
                }
            }

        return MockResponse().withWebSocketUpgrade(listener)
    }

    private fun helloMessage(protocolVersion: String): ByteArray =
        ServerMessage
            .newBuilder()
            .setHello(
                Hello
                    .newBuilder()
                    .setProtocolVersion(protocolVersion)
                    .setApiVersion(API_VERSION)
                    .setServerName("Control PC")
                    .build(),
            ).build()
            .toByteArray()

    private fun snapshotMessage(): ByteArray {
        val snapshot =
            Snapshot
                .newBuilder()
                .setStatus(
                    TelemetryStatus
                        .newBuilder()
                        .setAvailability(TelemetryAvailability.TELEMETRY_AVAILABILITY_AVAILABLE)
                        .build(),
                ).addSensors(SensorDescriptor.newBuilder().setId("sensor-1").build())
                .build()

        return ServerMessage
            .newBuilder()
            .setSnapshot(snapshot)
            .build()
            .toByteArray()
    }

    private companion object {
        const val LOOPBACK = "127.0.0.1"
        const val TOKEN = "token-de-prueba"
        const val API_VERSION = "v1"
        const val MESSAGE_COUNT = 2
        const val RECONNECT_REQUEST_COUNT = 2
        const val REQUEST_TIMEOUT_SECONDS = 5L
        const val TIMEOUT_SECONDS = 10_000L
        const val POLL_INTERVAL_MILLIS = 20L
        const val NORMAL_CLOSURE = 1000
    }
}
