package io.github.antoniorb1913.controlpc.discovery

import io.github.antoniorb1913.controlpc.pairing.PairingRecord
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class PairingRediscoveryTest {
    private val fingerprint = "0123abcd" + "0".repeat(56)
    private val pairing = pairing(host = "192.168.1.21")
    private val candidate = discovered(host = "192.168.1.20")

    @Test
    fun selectsOnlyMatchingCandidatesAtADifferentEndpoint() {
        val sameEndpoint = candidate.copy(host = pairing.host)
        val wrongApi = candidate.copy(apiVersion = "v2")
        val wrongPrefix = candidate.copy(fingerprintPrefix = "ffffffff")
        val duplicate = candidate.copy(serviceName = "Control PC 0123abcd bis")

        assertEquals(
            listOf(candidate),
            rediscoveryCandidates(pairing, listOf(sameEndpoint, wrongApi, wrongPrefix, candidate, duplicate)),
        )
    }

    @Test
    fun verifiesCandidatesUntilOneIsAdopted() =
        runTest {
            val alternative = candidate.copy(host = "192.168.1.22")
            val checked = mutableListOf<String>()
            val adopted = mutableListOf<DiscoveredPc>()
            val rediscovery =
                PairingRediscovery(
                    scope = this,
                    verifier = { _, host, _ ->
                        checked += host
                        host == alternative.host
                    },
                    onVerified = { _, discovered ->
                        adopted += discovered
                        true
                    },
                )

            rediscovery.onDiscovered(pairing, listOf(candidate, alternative))
            advanceUntilIdle()

            assertEquals(listOf(candidate.host, alternative.host), checked)
            assertEquals(listOf(alternative), adopted)
        }

    @Test
    fun doesNotAdoptWhenNoCandidateVerifies() =
        runTest {
            var adopted = false
            val rediscovery =
                PairingRediscovery(
                    scope = this,
                    verifier = { _, _, _ -> false },
                    onVerified = { _, _ ->
                        adopted = true
                        true
                    },
                )

            rediscovery.onDiscovered(pairing, listOf(candidate))
            advanceUntilIdle()

            assertFalse(adopted)
        }

    @Test
    fun ignoresAnUpdateWhileVerificationIsStillRunning() =
        runTest {
            val gate = CompletableDeferred<Unit>()
            var checks = 0
            val rediscovery =
                PairingRediscovery(
                    scope = this,
                    verifier = { _, _, _ ->
                        checks += 1
                        gate.await()
                        false
                    },
                    onVerified = { _, _ -> true },
                )

            rediscovery.onDiscovered(pairing, listOf(candidate))
            rediscovery.onDiscovered(pairing, listOf(candidate.copy(port = candidate.port + 1)))
            runCurrent()
            gate.complete(Unit)
            advanceUntilIdle()

            assertEquals(1, checks)
            assertTrue(rediscoveryCandidates(pairing, listOf(candidate)).isNotEmpty())
        }

    private fun pairing(host: String): PairingRecord =
        PairingRecord(
            host = host,
            port = 54444,
            fingerprint = fingerprint,
            pcName = "Control PC",
            deviceId = "A".repeat(22),
            deviceName = "Móvil de prueba",
            token = "B".repeat(43),
            permissions = setOf("monitor", "files"),
        )

    private fun discovered(host: String): DiscoveredPc =
        DiscoveredPc(
            serviceName = "Control PC 0123abcd",
            host = host,
            port = 54444,
            apiVersion = "v1",
            fingerprintPrefix = "0123abcd",
        )
}
