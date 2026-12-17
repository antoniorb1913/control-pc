@file:Suppress("MagicNumber")

package io.github.antoniorb1913.controlpc.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.antoniorb1913.controlpc.R
import io.github.antoniorb1913.controlpc.history.HistoryFailureKind
import io.github.antoniorb1913.controlpc.ui.theme.ControlPcColors

@Composable
internal fun HistoryCachedWarning(
    failure: HistoryFailureKind,
    onRetry: () -> Unit,
) {
    HistoryProblemNotice(
        message = historyFailureMessage(failure),
        detail = stringResource(R.string.history_cached_data),
        color = ControlPcColors.Error,
        onRetry = onRetry,
        testTag = "history-error-banner",
    )
}

@Composable
internal fun HistoryCacheWarning() {
    HistoryProblemNotice(
        message = stringResource(R.string.history_cache_save_warning),
        detail = null,
        color = ControlPcColors.Warning,
        onRetry = null,
        testTag = "history-cache-warning",
    )
}

@Composable
private fun HistoryProblemNotice(
    message: String,
    detail: String?,
    color: Color,
    onRetry: (() -> Unit)?,
    testTag: String,
) {
    val shape = RoundedCornerShape(NOTICE_CORNER_RADIUS)
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .testTag(testTag)
                .clip(shape)
                .background(color.copy(alpha = NOTICE_BACKGROUND_ALPHA))
                .border(width = 1.dp, color = color.copy(alpha = NOTICE_BORDER_ALPHA), shape = shape)
                .padding(horizontal = NOTICE_HORIZONTAL_PADDING, vertical = NOTICE_VERTICAL_PADDING),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = color,
            )
            if (detail != null) {
                Text(
                    text = detail,
                    style = MaterialTheme.typography.bodySmall,
                    color = ControlPcColors.TextSecondary,
                )
            }
        }
        if (onRetry != null) {
            TextButton(
                onClick = onRetry,
                modifier = Modifier.testTag("history-retry"),
            ) {
                Text(stringResource(R.string.history_retry))
            }
        }
    }
}

private val NOTICE_CORNER_RADIUS = 12.dp
private val NOTICE_HORIZONTAL_PADDING = 12.dp
private val NOTICE_VERTICAL_PADDING = 8.dp
private const val NOTICE_BACKGROUND_ALPHA = 0.12f
private const val NOTICE_BORDER_ALPHA = 0.45f
