@file:Suppress("MagicNumber")

package io.github.antoniorb1913.controlpc.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.antoniorb1913.controlpc.R
import io.github.antoniorb1913.controlpc.history.HistoryReportResult
import io.github.antoniorb1913.controlpc.history.HistoryReportUiState
import io.github.antoniorb1913.controlpc.history.HistoryReportValidationError
import io.github.antoniorb1913.controlpc.ui.theme.ControlPcColors

@Composable
internal fun HistoryReportStatusMessage(reportState: HistoryReportUiState) {
    if (reportState.generating) {
        Row(
            modifier = Modifier.fillMaxWidth().testTag("report-generating"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            CircularProgressIndicator(
                modifier = Modifier.size(PROGRESS_SIZE),
                strokeWidth = PROGRESS_STROKE,
            )
            Text(
                text = stringResource(R.string.report_generating),
                modifier = Modifier.padding(start = MESSAGE_GAP),
                style = MaterialTheme.typography.bodyLarge,
                color = ControlPcColors.TextSecondary,
            )
        }
        return
    }

    val message = historyReportMessage(reportState) ?: return
    Text(
        text = message.text,
        modifier = Modifier.fillMaxWidth().testTag(message.testTag),
        style = MaterialTheme.typography.bodyLarge,
        color = message.color,
    )
}

@Composable
private fun historyReportMessage(reportState: HistoryReportUiState): HistoryReportMessage? {
    reportState.failure?.let { failure ->
        return HistoryReportMessage(
            text = historyFailureMessage(failure),
            color = ControlPcColors.Error,
            testTag = "report-error",
        )
    }

    return when (val result = reportState.result) {
        is HistoryReportResult.Saved -> {
            val message =
                if (result.file.publicDownloads) {
                    stringResource(R.string.report_saved_public, result.file.fileName)
                } else {
                    stringResource(R.string.report_saved_private, result.file.fileName)
                }
            HistoryReportMessage(
                text = message,
                color = ControlPcColors.Teal,
                testTag = "report-saved",
            )
        }

        is HistoryReportResult.Invalid -> {
            HistoryReportMessage(
                text = historyReportValidationMessage(result.reason),
                color = ControlPcColors.Error,
                testTag = "report-error",
            )
        }

        HistoryReportResult.NoData -> {
            HistoryReportMessage(
                text = stringResource(R.string.report_no_data),
                color = ControlPcColors.Warning,
                testTag = "report-error",
            )
        }

        HistoryReportResult.SaveFailed -> {
            HistoryReportMessage(
                text = stringResource(R.string.report_save_failed),
                color = ControlPcColors.Error,
                testTag = "report-error",
            )
        }

        null -> null
    }
}

@Composable
internal fun historyReportValidationMessage(error: HistoryReportValidationError): String =
    stringResource(
        when (error) {
            HistoryReportValidationError.NoSensors -> R.string.report_error_no_sensors
            HistoryReportValidationError.TooManySensors -> R.string.report_error_too_many_sensors
            HistoryReportValidationError.InvalidRange -> R.string.report_error_invalid_range
            HistoryReportValidationError.RangeTooShort -> R.string.report_error_range_too_short
            HistoryReportValidationError.RangeTooLong -> R.string.report_error_range_too_long
            HistoryReportValidationError.EndInFuture -> R.string.report_error_end_in_future
        },
    )

private data class HistoryReportMessage(
    val text: String,
    val color: Color,
    val testTag: String,
)

private val PROGRESS_SIZE = 18.dp
private val PROGRESS_STROKE = 2.dp
private val MESSAGE_GAP = 8.dp
