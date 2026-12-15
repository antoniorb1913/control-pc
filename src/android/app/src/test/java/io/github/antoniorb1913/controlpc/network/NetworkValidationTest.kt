package io.github.antoniorb1913.controlpc.network

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NetworkValidationTest {
    @Test
    fun acceptsPrivateIpv4Addresses() {
        assertTrue(isPrivateIpv4("10.0.0.1"))
        assertTrue(isPrivateIpv4("172.16.0.1"))
        assertTrue(isPrivateIpv4("172.31.255.254"))
        assertTrue(isPrivateIpv4("192.168.0.1"))
    }

    @Test
    fun rejectsAddressesOutsidePrivateRanges() {
        assertFalse(isPrivateIpv4("172.15.0.1"))
        assertFalse(isPrivateIpv4("172.32.0.1"))
        assertFalse(isPrivateIpv4("192.169.0.1"))
        assertFalse(isPrivateIpv4("8.8.8.8"))
        assertFalse(isPrivateIpv4("127.0.0.1"))
        assertFalse(isPrivateIpv4("0.0.0.0"))
    }

    @Test
    fun rejectsMalformedIpv4Addresses() {
        assertFalse(isPrivateIpv4(""))
        assertFalse(isPrivateIpv4("192.168.01.1"))
        assertFalse(isPrivateIpv4("192.168.1"))
        assertFalse(isPrivateIpv4("192.168.1.1.1"))
        assertFalse(isPrivateIpv4("192.168.1.256"))
        assertFalse(isPrivateIpv4("192.168.1.a"))
        assertFalse(isPrivateIpv4("192.168.1.1 "))
    }

    @Test
    fun normalizesFingerprintToLowercase() {
        val uppercase = "0123456789ABCDEF".repeat(4)

        assertEquals("0123456789abcdef".repeat(4), normalizeFingerprint(uppercase))
    }

    @Test
    fun rejectsInvalidFingerprints() {
        assertNull(normalizeFingerprint(""))
        assertNull(normalizeFingerprint("a".repeat(63)))
        assertNull(normalizeFingerprint("a".repeat(65)))
        assertNull(normalizeFingerprint("z".repeat(64)))
        assertNull(normalizeFingerprint("aa:".repeat(32)))
    }

    @Test
    fun validatesBase64UrlValues() {
        assertTrue(isBase64UrlOfLength("A".repeat(22), 22))
        assertTrue(isBase64UrlOfLength("a-_0".repeat(11), 44))
        assertFalse(isBase64UrlOfLength("A".repeat(21), 22))
        assertFalse(isBase64UrlOfLength("A".repeat(23), 22))
        assertFalse(isBase64UrlOfLength("A".repeat(21) + "=", 22))
        assertFalse(isBase64UrlOfLength("A".repeat(21) + "/", 22))
    }
}
