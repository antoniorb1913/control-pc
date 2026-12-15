package io.github.antoniorb1913.controlpc.pairing

import io.github.antoniorb1913.controlpc.AppContract
import io.github.antoniorb1913.controlpc.network.isBase64UrlOfLength
import io.github.antoniorb1913.controlpc.network.isPrivateIpv4
import io.github.antoniorb1913.controlpc.network.isValidPort
import io.github.antoniorb1913.controlpc.network.normalizeFingerprint
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

internal data class PairingQr(
    val host: String,
    val port: Int,
    val fingerprint: String,
    val pairingId: String,
    val pairingCode: String,
    val pcName: String,
) {
    override fun toString(): String =
        "PairingQr(host=$host, port=$port, fingerprint=$fingerprint, " +
            "pairingId=$pairingId, pairingCode=<redacted>, pcName=$pcName)"
}

internal enum class PairingQrError {
    Malformed,
    UnsupportedVersion,
    UnsupportedApi,
    InvalidHost,
    InvalidPort,
    InvalidFingerprint,
    InvalidPairingId,
    InvalidPairingCode,
    InvalidName,
}

internal sealed interface PairingQrResult {
    data class Valid(
        val payload: PairingQr,
    ) : PairingQrResult

    data class Invalid(
        val error: PairingQrError,
    ) : PairingQrResult
}

@Serializable
private data class PairingQrDto(
    @SerialName("v") val version: String,
    @SerialName("api") val apiVersion: String,
    val host: String,
    val port: Int,
    val fingerprint: String,
    val pairingId: String,
    @SerialName("code") val pairingCode: String,
    val name: String,
)

internal object PairingQrParser {
    private val json =
        Json {
            ignoreUnknownKeys = true
        }

    fun parse(raw: String): PairingQrResult {
        val dto = decode(raw) ?: return PairingQrResult.Invalid(PairingQrError.Malformed)
        return validate(dto)
    }

    private fun decode(raw: String): PairingQrDto? =
        try {
            json.decodeFromString<PairingQrDto>(raw.trim())
        } catch (_: SerializationException) {
            null
        } catch (_: IllegalArgumentException) {
            null
        }

    private fun validate(dto: PairingQrDto): PairingQrResult {
        val fingerprint = normalizeFingerprint(dto.fingerprint)
        val pcName = DeviceNameValidator.normalize(dto.name)

        return when {
            dto.version != AppContract.QR_VERSION -> {
                PairingQrResult.Invalid(PairingQrError.UnsupportedVersion)
            }

            dto.apiVersion != AppContract.API_VERSION -> {
                PairingQrResult.Invalid(PairingQrError.UnsupportedApi)
            }

            !isPrivateIpv4(dto.host) -> PairingQrResult.Invalid(PairingQrError.InvalidHost)
            !isValidPort(dto.port) -> PairingQrResult.Invalid(PairingQrError.InvalidPort)
            fingerprint == null -> PairingQrResult.Invalid(PairingQrError.InvalidFingerprint)
            !isBase64UrlOfLength(dto.pairingId, AppContract.PAIRING_ID_LENGTH) -> {
                PairingQrResult.Invalid(PairingQrError.InvalidPairingId)
            }

            !isBase64UrlOfLength(dto.pairingCode, AppContract.PAIRING_CODE_LENGTH) -> {
                PairingQrResult.Invalid(PairingQrError.InvalidPairingCode)
            }

            pcName == null -> PairingQrResult.Invalid(PairingQrError.InvalidName)
            else ->
                PairingQrResult.Valid(
                    PairingQr(
                        host = dto.host,
                        port = dto.port,
                        fingerprint = fingerprint,
                        pairingId = dto.pairingId,
                        pairingCode = dto.pairingCode,
                        pcName = pcName,
                    ),
                )
        }
    }
}
