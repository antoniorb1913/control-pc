package io.github.antoniorb1913.controlpc.network

import io.github.antoniorb1913.controlpc.AppContract
import java.util.Locale

internal fun normalizeFingerprint(raw: String): String? {
    val valid = raw.length == AppContract.FINGERPRINT_LENGTH && raw.all(::isHexCharacter)
    return raw.takeIf { valid }?.lowercase(Locale.ROOT)
}

internal fun isPrivateIpv4(host: String): Boolean {
    val parts = host.split('.')
    val valid = parts.size == IPV4_OCTETS && parts.all(::isValidOctet)

    if (!valid) {
        return false
    }

    val octets = IntArray(IPV4_OCTETS) { parts[it].toInt() }

    return when (octets[0]) {
        PRIVATE_CLASS_A -> true
        PRIVATE_CLASS_B -> octets[1] in CLASS_B_SECOND_RANGE
        PRIVATE_CLASS_C -> octets[1] == PRIVATE_CLASS_C_SECOND
        else -> false
    }
}

internal fun isValidPort(port: Int): Boolean = port in AppContract.MIN_PORT..AppContract.MAX_PORT

internal fun isBase64UrlOfLength(
    value: String,
    expectedLength: Int,
): Boolean {
    if (value.length != expectedLength) {
        return false
    }

    return value.all {
        it in 'A'..'Z' || it in 'a'..'z' || it in '0'..'9' || it == '-' || it == '_'
    }
}

private fun isHexCharacter(character: Char): Boolean = character in '0'..'9' || character.lowercaseChar() in 'a'..'f'

private fun isValidOctet(part: String): Boolean {
    val value = part.toIntOrNull()
    val hasNoLeadingZero = part.length == 1 || part.first() != '0'
    return value != null && value in OCTET_RANGE && hasNoLeadingZero
}

private const val IPV4_OCTETS = 4
private val OCTET_RANGE = 0..255
private const val PRIVATE_CLASS_A = 10
private const val PRIVATE_CLASS_B = 172
private const val PRIVATE_CLASS_C = 192
private const val PRIVATE_CLASS_C_SECOND = 168
private val CLASS_B_SECOND_RANGE = 16..31
