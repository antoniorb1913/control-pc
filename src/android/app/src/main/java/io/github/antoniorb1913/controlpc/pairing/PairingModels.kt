package io.github.antoniorb1913.controlpc.pairing

internal data class PairingRecord(
    val host: String,
    val port: Int,
    val fingerprint: String,
    val pcName: String,
    val deviceId: String,
    val deviceName: String,
    val token: String,
    val permissions: Set<String>,
) {
    override fun toString(): String =
        "PairingRecord(host=$host, port=$port, fingerprint=$fingerprint, " +
            "pcName=$pcName, deviceId=$deviceId, deviceName=$deviceName, " +
            "permissions=$permissions, token=<redacted>)"
}

internal enum class PairingFailureKind {
    Network,
    SecureConnection,
    Rejected,
    Server,
    InvalidResponse,
}

internal class PairingException(
    val kind: PairingFailureKind,
    val serverMessage: String? = null,
) : Exception()
