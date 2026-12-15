package io.github.antoniorb1913.controlpc.discovery

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DiscoveryParsingTest {
    @Test
    fun extractsFingerprintPrefixFromServiceName() {
        assertEquals("0123abcd", fingerprintPrefixFromServiceName("Control PC 0123abcd"))
        assertEquals("0123abcd", fingerprintPrefixFromServiceName("Control PC 0123ABCD"))
    }

    @Test
    fun rejectsServiceNamesWithoutValidPrefix() {
        assertNull(fingerprintPrefixFromServiceName("Control PC"))
        assertNull(fingerprintPrefixFromServiceName("Control PC 0123abc"))
        assertNull(fingerprintPrefixFromServiceName("Control PC 0123abcg"))
    }

    @Test
    fun matchesDiscoveryOnlyWhenApiAndPrefixMatch() {
        val fingerprint = "0123abcd" + "0".repeat(56)
        val discovered = discovered(apiVersion = "v1")

        assertTrue(matchesPairing(discovered, fingerprint))
        assertFalse(matchesPairing(discovered.copy(fingerprintPrefix = "ffffffff"), fingerprint))
        assertFalse(matchesPairing(discovered.copy(apiVersion = "v2"), fingerprint))
    }

    private fun discovered(apiVersion: String): DiscoveredPc =
        DiscoveredPc(
            serviceName = "Control PC 0123abcd",
            host = "192.168.1.20",
            port = 5443,
            apiVersion = apiVersion,
            fingerprintPrefix = "0123abcd",
        )
}
