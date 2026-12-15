package io.github.antoniorb1913.controlpc

import okhttp3.tls.HeldCertificate
import java.util.concurrent.TimeUnit

internal fun createTestCertificate(validityDays: Long = 1): HeldCertificate {
    val builder =
        HeldCertificate
            .Builder()
            .commonName("localhost")
            .addSubjectAlternativeName("localhost")
            .addSubjectAlternativeName("127.0.0.1")

    if (validityDays >= 0) {
        builder.duration(validityDays, TimeUnit.DAYS)
    } else {
        val now = System.currentTimeMillis()
        builder.validityInterval(now - TimeUnit.DAYS.toMillis(2), now - TimeUnit.DAYS.toMillis(1))
    }

    return builder.build()
}

internal fun testFingerprintBytes(fingerprint: String): ByteArray {
    require(fingerprint.length % 2 == 0) { "La huella debe tener un número par de caracteres." }

    return ByteArray(fingerprint.length / 2) { index ->
        fingerprint.substring(index * 2, index * 2 + 2).toInt(16).toByte()
    }
}
