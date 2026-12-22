package io.github.antoniorb1913.controlpc.pairing

import io.github.antoniorb1913.controlpc.AppContract
import io.github.antoniorb1913.controlpc.network.AgentTls
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException

internal fun interface PairingEndpointVerifier {
    suspend fun verify(
        pairing: PairingRecord,
        host: String,
        port: Int,
    ): Boolean
}

internal class HttpPairingEndpointVerifier(
    private val clientFactory: (String) -> OkHttpClient = AgentTls::createHttpClient,
) : PairingEndpointVerifier {
    private var cachedFingerprint: String? = null
    private var cachedClient: OkHttpClient? = null

    override suspend fun verify(
        pairing: PairingRecord,
        host: String,
        port: Int,
    ): Boolean =
        withContext(Dispatchers.IO) {
            val request =
                Request
                    .Builder()
                    .url(
                        "https://$host:$port"
                            .toHttpUrl()
                            .newBuilder()
                            .addPathSegments(AppContract.ME_PATH.removePrefix("/"))
                            .build(),
                    ).header("Authorization", "Bearer ${pairing.token}")
                    .build()

            try {
                clientFor(pairing.fingerprint).newCall(request).execute().use { response ->
                    response.isSuccessful
                }
            } catch (_: IOException) {
                false
            }
        }

    private fun clientFor(fingerprint: String): OkHttpClient =
        synchronized(this) {
            if (cachedFingerprint != fingerprint) {
                cachedClient = clientFactory(fingerprint)
                cachedFingerprint = fingerprint
            }

            checkNotNull(cachedClient)
        }
}
