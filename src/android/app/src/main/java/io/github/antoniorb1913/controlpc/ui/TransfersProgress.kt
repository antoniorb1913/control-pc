@file:Suppress("MagicNumber")

package io.github.antoniorb1913.controlpc.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.antoniorb1913.controlpc.R
import io.github.antoniorb1913.controlpc.ui.theme.ControlPcColors

@Composable
internal fun TransfersActiveTransferContent(
    active: ActiveTransfer,
    queuedUploadCount: Int,
    modifier: Modifier = Modifier,
) {
    val statusText = activeTransferStatusText(active)
    val statusColor = activeTransferStatusColor(active)
    val percent = active.progressPercentOrNull()
    val queuedCount = if (active is ActiveTransfer.Upload) queuedUploadCount else 0

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = statusText,
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.labelLarge,
                color = statusColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (percent != null) {
                Text(
                    text = stringResource(R.string.transfers_percent_format, percent),
                    style = MaterialTheme.typography.labelLarge,
                    color = ControlPcColors.TextPrimary,
                )
            }
        }
        Text(
            text = active.displayName,
            style = MaterialTheme.typography.titleMedium,
            color = ControlPcColors.TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        TransferProgressBar(
            progress = active.progressFractionOrNull(),
            modifier = Modifier.fillMaxWidth(),
        )
        Text(
            text = transferProgressText(active.transferredBytes, active.totalBytes),
            style = MaterialTheme.typography.bodySmall,
            color = ControlPcColors.TextSecondary,
        )
        if (queuedCount > 0) {
            Text(
                text = stringResource(R.string.transfers_queue_count_format, queuedCount),
                style = MaterialTheme.typography.bodySmall,
                color = ControlPcColors.TextSecondary,
            )
        }
    }
}

@Composable
private fun activeTransferStatusText(active: ActiveTransfer): String =
    when (active) {
        is ActiveTransfer.Upload -> uploadStatusText(active.task.status)
        is ActiveTransfer.Download -> downloadStatusText(active.task.status)
    }

private fun activeTransferStatusColor(active: ActiveTransfer): Color =
    when (active) {
        is ActiveTransfer.Upload -> uploadStatusColor(active.task.status)
        is ActiveTransfer.Download -> downloadStatusColor(active.task.status)
    }

@Composable
internal fun TransfersProgressOverlay(
    active: ActiveTransfer,
    queuedUploadCount: Int,
    onHide: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onHide)
    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier =
                Modifier
                    .matchParentSize()
                    .background(Color.Black.copy(alpha = OVERLAY_SCRIM_ALPHA))
                    .pointerInput(Unit) {
                        awaitPointerEventScope {
                            while (true) {
                                awaitPointerEvent().changes.forEach { change -> change.consume() }
                            }
                        }
                    },
        )
        TransfersProgressPopup(
            active = active,
            queuedUploadCount = queuedUploadCount,
            onHide = onHide,
            onCancel = onCancel,
        )
    }
}

@Composable
private fun TransfersProgressPopup(
    active: ActiveTransfer,
    queuedUploadCount: Int,
    onHide: () -> Unit,
    onCancel: () -> Unit,
) {
    val accent =
        when (active) {
            is ActiveTransfer.Upload -> ControlPcColors.TransferAccent
            is ActiveTransfer.Download -> ControlPcColors.DashboardBlue
        }
    Card(
        modifier =
            Modifier
                .padding(horizontal = 24.dp)
                .widthIn(max = 380.dp)
                .fillMaxWidth()
                .testTag("transfers-progress-popup")
                .interiorGlassPanel(
                    accent = accent,
                    cornerRadius = 26.dp,
                ),
        shape = RoundedCornerShape(26.dp),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(22.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                TransferIllustration(
                    modifier = Modifier.size(34.dp),
                    accent = accent,
                    withHalo = false,
                )
                Text(
                    text = stringResource(R.string.transfers_progress_popup_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = ControlPcColors.TextPrimary,
                )
            }
            TransfersActiveTransferContent(
                active = active,
                queuedUploadCount = queuedUploadCount,
                modifier = Modifier.fillMaxWidth(),
            )
            TransfersProgressActions(onHide = onHide, onCancel = onCancel)
        }
    }
}

@Composable
private fun TransfersProgressActions(
    onHide: () -> Unit,
    onCancel: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
    ) {
        InteriorTextButton(
            text = stringResource(R.string.transfers_progress_hide),
            onClick = onHide,
            accent = ControlPcColors.TransferAccent,
            compact = true,
            modifier = Modifier.testTag("transfers-progress-hide"),
        )
        InteriorTextButton(
            text = stringResource(R.string.transfers_action_cancel),
            onClick = onCancel,
            accent = ControlPcColors.Error,
            compact = true,
            modifier = Modifier.testTag("transfers-progress-cancel"),
        )
    }
}

private const val OVERLAY_SCRIM_ALPHA = 0.58f
