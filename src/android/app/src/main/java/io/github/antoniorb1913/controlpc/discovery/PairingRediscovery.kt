package io.github.antoniorb1913.controlpc.discovery

import io.github.antoniorb1913.controlpc.pairing.PairingEndpointVerifier
import io.github.antoniorb1913.controlpc.pairing.PairingRecord
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

internal fun rediscoveryCandidates(
    pairing: PairingRecord,
    discoveredPcs: List<DiscoveredPc>,
): List<DiscoveredPc> =
    discoveredPcs
        .filter { discovered ->
            matchesPairing(discovered, pairing.fingerprint) &&
                (discovered.host != pairing.host || discovered.port != pairing.port)
        }.distinctBy { discovered -> discovered.host to discovered.port }

internal class PairingRediscovery(
    private val scope: CoroutineScope,
    private val verifier: PairingEndpointVerifier,
    private val onVerified: suspend (PairingRecord, DiscoveredPc) -> Boolean,
) {
    private var job: Job? = null

    fun onDiscovered(
        pairing: PairingRecord?,
        discoveredPcs: List<DiscoveredPc>,
    ) {
        if (pairing == null) {
            cancel()
            return
        }

        val candidates = rediscoveryCandidates(pairing, discoveredPcs)

        if (candidates.isEmpty() || job?.isActive == true) {
            return
        }

        job =
            scope.launch {
                for (candidate in candidates) {
                    val verified = verifier.verify(pairing, candidate.host, candidate.port)

                    if (verified && onVerified(pairing, candidate)) {
                        return@launch
                    }
                }
            }
    }

    fun cancel() {
        job?.cancel()
        job = null
    }
}
