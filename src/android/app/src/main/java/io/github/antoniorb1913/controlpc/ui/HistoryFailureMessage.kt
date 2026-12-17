package io.github.antoniorb1913.controlpc.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import io.github.antoniorb1913.controlpc.R
import io.github.antoniorb1913.controlpc.history.HistoryFailureKind

@Composable
internal fun historyFailureMessage(failure: HistoryFailureKind): String =
    stringResource(
        when (failure) {
            HistoryFailureKind.MissingPairing -> R.string.history_error_missing_pairing
            HistoryFailureKind.Network -> R.string.history_error_network
            HistoryFailureKind.SecureConnection -> R.string.history_error_secure
            HistoryFailureKind.Unauthorized -> R.string.history_error_unauthorized
            HistoryFailureKind.Forbidden -> R.string.history_error_forbidden
            HistoryFailureKind.InvalidRequest -> R.string.history_error_invalid_request
            HistoryFailureKind.NotFound -> R.string.history_error_not_found
            HistoryFailureKind.Unavailable -> R.string.history_error_unavailable
            HistoryFailureKind.Server -> R.string.history_error_server
            HistoryFailureKind.InvalidResponse -> R.string.history_error_invalid_response
        },
    )
