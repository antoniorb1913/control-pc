@file:Suppress("MagicNumber")

package io.github.antoniorb1913.controlpc.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.antoniorb1913.controlpc.R
import io.github.antoniorb1913.controlpc.history.HistoryFailureKind
import io.github.antoniorb1913.controlpc.ui.theme.ControlPcColors

@Composable
internal fun HistoryLoading(modifier: Modifier = Modifier) {
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Text(
            text = stringResource(R.string.history_loading),
            modifier = Modifier.testTag("history-loading"),
            style = MaterialTheme.typography.bodyLarge,
            color = ControlPcColors.TextSecondary,
        )
    }
}

@Composable
internal fun HistoryEmptyProfile(modifier: Modifier = Modifier) {
    HistoryCenteredMessage(
        title = stringResource(R.string.history_empty_profile_title),
        message = stringResource(R.string.history_empty_profile_text),
        testTag = "history-empty-profile",
        modifier = modifier,
    )
}

@Composable
internal fun HistoryEmptyRange(modifier: Modifier = Modifier) {
    HistoryCenteredMessage(
        title = stringResource(R.string.history_empty_title),
        message = stringResource(R.string.history_empty_text),
        testTag = "history-empty",
        modifier = modifier,
    )
}

@Composable
private fun HistoryCenteredMessage(
    title: String,
    message: String,
    testTag: String,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier.testTag(testTag),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = ControlPcColors.TextPrimary,
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(MESSAGE_GAP))
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = ControlPcColors.TextSecondary,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
internal fun HistoryErrorState(
    failure: HistoryFailureKind,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier.testTag("history-error"),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                text = historyFailureMessage(failure),
                style = MaterialTheme.typography.bodyLarge,
                color = ControlPcColors.Error,
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(MESSAGE_GAP))
            TextButton(
                onClick = onRetry,
                modifier = Modifier.testTag("history-retry"),
            ) {
                Text(stringResource(R.string.history_retry))
            }
        }
    }
}

@Composable
internal fun HistoryUpdatingNotice() {
    Text(
        text = stringResource(R.string.history_updating),
        modifier =
            Modifier
                .fillMaxWidth()
                .testTag("history-updating")
                .padding(bottom = UPDATING_BOTTOM_PADDING),
        style = MaterialTheme.typography.bodySmall,
        color = ControlPcColors.TextSecondary,
    )
}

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

private val MESSAGE_GAP = 8.dp
private val UPDATING_BOTTOM_PADDING = 6.dp
