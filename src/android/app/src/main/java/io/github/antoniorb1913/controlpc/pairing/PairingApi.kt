package io.github.antoniorb1913.controlpc.pairing

import io.github.antoniorb1913.controlpc.AppContract
import io.github.antoniorb1913.controlpc.network.isBase64UrlOfLength
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import java.io.IOException
import java.security.cert.CertificateException
import javax.net.ssl.SSLHandshakeException
import javax.net.ssl.SSLPeerUnverifiedException

@Serializable
private data class PairingCompleteDto(
    val pairingId: String,
    val pairingCode: String,
    val deviceName: String,
)

@Serializable
private data class PairingResponseDto(
    val deviceId: String,
    val token: String,
    val permissions: List<String>,
)

@Serializable
private data class ApiErrorDto(
    val error: String,
    val message: String,
)

internal data class PairingCredentials(
    val deviceId: String,
    val token: String,
    val permissions: Set<String>,
) {
    override fun toString(): String =
        "PairingCredentials(deviceId=$deviceId, token=<redacted>, permissions=$permissions)"
}

internal class PairingApi(
    private val client: OkHttpClient,
    private val host: String,
    private val port: Int,
) {
    private val json =
        Json {
            ignoreUnknownKeys = true
            encodeDefaults = true
        }

    suspend fun completePairing(
        pairingId: String,
        pairingCode: String,
        deviceName: String,
    ): PairingCredentials =
        withContext(Dispatchers.IO) {
            val request = buildRequest(pairingId, pairingCode, deviceName)

            try {
                client.newCall(request).execute().use { response ->
                    handleResponse(response)
                }
            } catch (exception: IOException) {
                throw PairingException(networkFailureKind(exception))
            }
        }

    private fun buildRequest(
        pairingId: String,
        pairingCode: String,
        deviceName: String,
    ): Request {
        val url =
            "https://$host:$port"
                .toHttpUrl()
                .newBuilder()
                .addPathSegments(AppContract.PAIRING_COMPLETE_PATH.removePrefix("/"))
                .build()
        val payload =
            json.encodeToString(
                PairingCompleteDto(
                    pairingId = pairingId,
                    pairingCode = pairingCode,
                    deviceName = deviceName,
                ),
            )

        return Request
            .Builder()
            .url(url)
            .header("Accept", "application/json")
            .post(payload.toRequestBody(JSON_MEDIA_TYPE))
            .build()
    }

    private fun handleResponse(response: Response): PairingCredentials {
        val body = response.body.string()

        if (response.code == HTTP_OK) {
            return parseCredentials(body)
        }

        val kind =
            when (response.code) {
                HTTP_BAD_REQUEST, HTTP_UNAUTHORIZED -> PairingFailureKind.Rejected
                HTTP_NOT_FOUND -> PairingFailureKind.InvalidResponse
                else -> PairingFailureKind.Server
            }

        throw PairingException(kind, parseServerMessage(body))
    }

    private fun parseCredentials(body: String): PairingCredentials {
        val dto = decodeCredentials(body) ?: throw PairingException(PairingFailureKind.InvalidResponse)

        if (!hasValidCredentials(dto)) {
            throw PairingException(PairingFailureKind.InvalidResponse)
        }

        return PairingCredentials(
            deviceId = dto.deviceId,
            token = dto.token,
            permissions = dto.permissions.toSet(),
        )
    }

    private fun decodeCredentials(body: String): PairingResponseDto? =
        try {
            json.decodeFromString<PairingResponseDto>(body)
        } catch (_: SerializationException) {
            null
        } catch (_: IllegalArgumentException) {
            null
        }

    private fun hasValidCredentials(dto: PairingResponseDto): Boolean {
        val validIdentifiers =
            isBase64UrlOfLength(dto.deviceId, AppContract.DEVICE_ID_LENGTH) &&
                isBase64UrlOfLength(dto.token, AppContract.TOKEN_LENGTH)
        val validPermissions =
            dto.permissions.isNotEmpty() &&
                dto.permissions.none { it.isBlank() }

        return validIdentifiers && validPermissions
    }

    private fun parseServerMessage(body: String): String? =
        try {
            json.decodeFromString<ApiErrorDto>(body).message.takeIf { it.isNotBlank() }
        } catch (_: SerializationException) {
            null
        } catch (_: IllegalArgumentException) {
            null
        }

    private fun networkFailureKind(exception: IOException): PairingFailureKind =
        if (isTlsFailure(exception)) {
            PairingFailureKind.SecureConnection
        } else {
            PairingFailureKind.Network
        }

    private fun isTlsFailure(exception: Throwable): Boolean =
        generateSequence(exception) { it.cause }.any {
            it is SSLHandshakeException ||
                it is SSLPeerUnverifiedException ||
                it is CertificateException
        }

    private companion object {
        val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
    }
}

private const val HTTP_OK = 200
private const val HTTP_BAD_REQUEST = 400
private const val HTTP_UNAUTHORIZED = 401
private const val HTTP_NOT_FOUND = 404
