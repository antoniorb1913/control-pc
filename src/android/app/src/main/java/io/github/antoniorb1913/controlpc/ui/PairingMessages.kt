package io.github.antoniorb1913.controlpc.ui

import android.content.Context
import androidx.annotation.StringRes
import io.github.antoniorb1913.controlpc.R
import io.github.antoniorb1913.controlpc.pairing.PairingException
import io.github.antoniorb1913.controlpc.pairing.PairingFailureKind
import io.github.antoniorb1913.controlpc.pairing.PairingQrError

internal fun Context.qrErrorMessage(error: PairingQrError): String {
    val resource =
        when (error) {
            PairingQrError.Malformed -> R.string.qr_error_malformed
            PairingQrError.UnsupportedVersion -> R.string.qr_error_unsupported_version
            PairingQrError.UnsupportedApi -> R.string.qr_error_unsupported_api
            PairingQrError.InvalidHost -> R.string.qr_error_invalid_host
            PairingQrError.InvalidPort -> R.string.qr_error_invalid_port
            PairingQrError.InvalidFingerprint -> R.string.qr_error_invalid_fingerprint
            PairingQrError.InvalidPairingId -> R.string.qr_error_invalid_pairing_id
            PairingQrError.InvalidPairingCode -> R.string.qr_error_invalid_pairing_code
            PairingQrError.InvalidName -> R.string.qr_error_invalid_name
        }

    return getString(resource)
}

internal fun Context.pairingErrorMessage(exception: PairingException): String {
    val serverMessage = exception.serverMessage?.takeIf { it.isNotBlank() }

    return when (exception.kind) {
        PairingFailureKind.Network -> getString(R.string.pairing_error_network)
        PairingFailureKind.SecureConnection -> getString(R.string.pairing_error_secure)
        PairingFailureKind.Rejected -> serverMessage ?: getString(R.string.pairing_error_rejected)
        PairingFailureKind.Server -> serverMessage ?: getString(R.string.pairing_error_server)
        PairingFailureKind.InvalidResponse -> getString(R.string.pairing_error_invalid_response)
    }
}

internal fun Context.uiText(
    @StringRes resourceId: Int,
): String = getString(resourceId)
