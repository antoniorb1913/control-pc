package io.github.antoniorb1913.controlpc.network

import android.annotation.SuppressLint
import okhttp3.OkHttpClient
import java.security.MessageDigest
import java.security.cert.CertificateException
import java.security.cert.X509Certificate
import java.util.concurrent.TimeUnit
import javax.net.ssl.SSLContext
import javax.net.ssl.X509TrustManager

internal object AgentTls {
    fun createHttpClient(fingerprint: String): OkHttpClient =
        pinnedBuilder(fingerprint)
            .connectTimeout(CONNECT_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .readTimeout(HTTP_READ_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .writeTimeout(HTTP_WRITE_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .callTimeout(HTTP_CALL_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .build()

    fun createWebSocketClient(fingerprint: String): OkHttpClient =
        pinnedBuilder(fingerprint)
            .connectTimeout(CONNECT_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .readTimeout(0, TimeUnit.SECONDS)
            .writeTimeout(HTTP_WRITE_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .pingInterval(PING_INTERVAL_SECONDS, TimeUnit.SECONDS)
            .build()

    fun createTransferHttpClient(fingerprint: String): OkHttpClient =
        pinnedBuilder(fingerprint)
            .connectTimeout(CONNECT_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .readTimeout(TRANSFER_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .writeTimeout(TRANSFER_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .build()

    fun createCleanupHttpClient(fingerprint: String): OkHttpClient =
        pinnedBuilder(fingerprint)
            .connectTimeout(CONNECT_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .readTimeout(CLEANUP_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .writeTimeout(TRANSFER_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .callTimeout(CLEANUP_CALL_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .build()

    private fun pinnedBuilder(fingerprint: String): OkHttpClient.Builder {
        val normalized =
            normalizeFingerprint(fingerprint)
                ?: throw IllegalArgumentException("La huella del certificado no es válida.")
        val trustManager = PinnedCertificateTrustManager(decodeFingerprint(normalized))
        val sslContext = SSLContext.getInstance("TLS")
        sslContext.init(null, arrayOf(trustManager), null)

        return OkHttpClient
            .Builder()
            .sslSocketFactory(sslContext.socketFactory, trustManager)
            // La identidad se fija por huella del certificado, no por nombre: la IP puede cambiar
            // sin que cambie el certificado del PC.
            .hostnameVerifier { _, _ -> true }
    }

    private fun decodeFingerprint(normalized: String): ByteArray =
        ByteArray(normalized.length / HEX_CHARS_PER_BYTE) { index ->
            val start = index * HEX_CHARS_PER_BYTE
            normalized.substring(start, start + HEX_CHARS_PER_BYTE).toInt(HEX_RADIX).toByte()
        }

    private const val HEX_CHARS_PER_BYTE = 2
    private const val HEX_RADIX = 16
    private const val CONNECT_TIMEOUT_SECONDS = 5L
    private const val HTTP_READ_TIMEOUT_SECONDS = 10L
    private const val HTTP_WRITE_TIMEOUT_SECONDS = 10L
    private const val HTTP_CALL_TIMEOUT_SECONDS = 15L
    private const val TRANSFER_TIMEOUT_SECONDS = 60L
    private const val CLEANUP_TIMEOUT_SECONDS = 900L
    private const val CLEANUP_CALL_TIMEOUT_SECONDS = 1_200L
    private const val PING_INTERVAL_SECONDS = 20L
}

// La identidad se valida aquí contra la huella del QR; no se admite otra cadena de certificados.
@SuppressLint("CustomX509TrustManager")
internal class PinnedCertificateTrustManager(
    expectedFingerprint: ByteArray,
) : X509TrustManager {
    private val expectedFingerprint = expectedFingerprint.copyOf()

    override fun checkClientTrusted(
        chain: Array<out X509Certificate>?,
        authType: String?,
    ): Unit = throw CertificateException("No se admite autenticación de cliente.")

    override fun checkServerTrusted(
        chain: Array<out X509Certificate>?,
        authType: String?,
    ) {
        val leaf =
            chain?.firstOrNull()
                ?: throw CertificateException("El servidor no presentó un certificado.")
        leaf.checkValidity()

        val actualFingerprint = MessageDigest.getInstance("SHA-256").digest(leaf.encoded)

        if (!MessageDigest.isEqual(expectedFingerprint, actualFingerprint)) {
            throw CertificateException("La huella del certificado no coincide con la del QR.")
        }
    }

    override fun getAcceptedIssuers(): Array<X509Certificate> = emptyArray()
}

internal fun sha256Fingerprint(certificate: X509Certificate): String {
    val digest = MessageDigest.getInstance("SHA-256").digest(certificate.encoded)
    return digest.joinToString(separator = "") { byte -> "%02x".format(byte) }
}
