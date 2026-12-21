package io.github.antoniorb1913.controlpc.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import io.github.antoniorb1913.controlpc.R
import io.github.antoniorb1913.controlpc.cleanup.CleanupFailure
import io.github.antoniorb1913.controlpc.cleanup.CleanupFailureKind

internal fun cleanupPluralCount(value: Long): Int = value.coerceIn(0L, Int.MAX_VALUE.toLong()).toInt()

@Composable
internal fun cleanupFileCountLabel(count: Long): String {
    val value = cleanupPluralCount(count)
    return pluralStringResource(R.plurals.cleanup_file_count, value, value)
}

@Composable
internal fun cleanupFailureText(failure: CleanupFailure): String = stringResource(cleanupFailureResource(failure))

private fun cleanupFailureResource(failure: CleanupFailure): Int =
    when (failure.kind) {
        CleanupFailureKind.MissingPairing -> R.string.cleanup_failure_pairing
        CleanupFailureKind.PermissionRequired -> R.string.cleanup_failure_permission
        CleanupFailureKind.Network -> R.string.cleanup_failure_network
        CleanupFailureKind.SecureConnection -> R.string.cleanup_failure_secure
        CleanupFailureKind.Unauthorized -> R.string.cleanup_failure_unauthorized
        CleanupFailureKind.InvalidRequest -> R.string.cleanup_failure_invalid_request
        CleanupFailureKind.PreviewExpired -> R.string.cleanup_failure_expired
        CleanupFailureKind.CategoryUnavailable -> R.string.cleanup_failure_category
        CleanupFailureKind.Conflict -> R.string.cleanup_failure_conflict
        CleanupFailureKind.Unavailable -> R.string.cleanup_failure_unavailable
        CleanupFailureKind.Server -> R.string.cleanup_failure_server
        CleanupFailureKind.InvalidResponse -> R.string.cleanup_failure_invalid_response
    }
