@file:Suppress("MagicNumber")

package io.github.antoniorb1913.controlpc.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.antoniorb1913.controlpc.R
import io.github.antoniorb1913.controlpc.files.FilesUiState
import io.github.antoniorb1913.controlpc.files.RemoteFileTransfer
import io.github.antoniorb1913.controlpc.ui.theme.ControlPcColors

@Composable
internal fun TransfersDashboardContent(
    state: FilesUiState,
    modifier: Modifier = Modifier,
) {
    when (val status = state.dashboardTransferStatus()) {
        DashboardTransferStatus.PermissionRequired -> TransfersDashboardPermission(modifier)
        is DashboardTransferStatus.NeedsAttention ->
            TransfersDashboardAttention(status.count, modifier)

        is DashboardTransferStatus.Active ->
            TransfersDashboardActive(
                active = status.transfer,
                queuedUploadCount = state.queuedUploadCount(),
                modifier = modifier,
            )

        DashboardTransferStatus.Unavailable -> TransfersDashboardUnavailable(modifier)
        DashboardTransferStatus.Loading -> TransfersDashboardLoading(modifier)
        is DashboardTransferStatus.Latest ->
            TransfersDashboardLatest(
                transfer = status.transfer,
                modifier = modifier,
            )

        DashboardTransferStatus.Empty -> TransfersDashboardEmpty(modifier)
    }
}

@Composable
private fun TransfersDashboardPermission(modifier: Modifier = Modifier) {
    TransfersDashboardMessage(
        title = stringResource(R.string.transfers_permission_missing_title),
        detail = stringResource(R.string.transfers_dashboard_permission_detail),
        modifier = modifier,
        accent = ControlPcColors.Warning,
    )
}

@Composable
private fun TransfersDashboardAttention(
    count: Int,
    modifier: Modifier = Modifier,
) {
    TransfersDashboardMessage(
        title =
            pluralStringResource(
                R.plurals.transfers_dashboard_attention,
                count,
                count,
            ),
        detail = stringResource(R.string.transfers_dashboard_attention_detail),
        modifier = modifier,
        accent = ControlPcColors.Warning,
    )
}

@Composable
private fun TransfersDashboardActive(
    active: ActiveTransfer,
    queuedUploadCount: Int,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.CenterStart,
    ) {
        TransfersActiveTransferContent(
            active = active,
            queuedUploadCount = queuedUploadCount,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun TransfersDashboardUnavailable(modifier: Modifier = Modifier) {
    TransfersDashboardMessage(
        title = stringResource(R.string.transfers_dashboard_unavailable),
        detail = stringResource(R.string.transfers_dashboard_unavailable_detail),
        modifier = modifier,
        accent = ControlPcColors.Warning,
    )
}

@Composable
private fun TransfersDashboardLoading(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(7.dp, Alignment.CenterVertically),
    ) {
        TransferProgressBar(
            progress = null,
            modifier = Modifier.fillMaxWidth(),
        )
        Text(
            text = stringResource(R.string.transfers_recent_loading),
            style = MaterialTheme.typography.bodySmall,
            color = ControlPcColors.TextSecondary,
        )
    }
}

@Composable
private fun TransfersDashboardEmpty(modifier: Modifier = Modifier) {
    DashboardCardPreview(
        accent = ControlPcColors.Teal,
        label = stringResource(R.string.transfers_dashboard_empty),
        description = stringResource(R.string.dashboard_transfers_preview),
        illustration = { artModifier ->
            TransferIllustration(artModifier, ControlPcColors.Teal)
        },
        modifier = modifier,
    )
}

@Composable
private fun TransfersDashboardMessage(
    title: String,
    detail: String,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.CenterStart,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = accent,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = detail,
                style = MaterialTheme.typography.bodySmall,
                color = ControlPcColors.TextSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun TransfersDashboardLatest(
    transfer: RemoteFileTransfer,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.CenterStart,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = latestTransferLabel(transfer.direction),
                style = MaterialTheme.typography.labelLarge,
                color = ControlPcColors.TextSecondary,
            )
            Text(
                text = transfer.name,
                style = MaterialTheme.typography.titleMedium,
                color = ControlPcColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = remoteTransferStatusText(transfer.status),
                    style = MaterialTheme.typography.labelMedium,
                    color = remoteTransferStatusColor(transfer.status),
                )
                Text(
                    text = "·",
                    style = MaterialTheme.typography.labelMedium,
                    color = ControlPcColors.TextSecondary,
                )
                Text(
                    text = formatTransferSize(transfer.totalBytes),
                    style = MaterialTheme.typography.labelMedium,
                    color = ControlPcColors.TextSecondary,
                )
                Text(
                    text = "·",
                    style = MaterialTheme.typography.labelMedium,
                    color = ControlPcColors.TextSecondary,
                )
                Text(
                    text = transferRelativeTimeText(transfer.updatedAtUtcMillis),
                    style = MaterialTheme.typography.labelMedium,
                    color = ControlPcColors.TextSecondary,
                )
            }
        }
    }
}
