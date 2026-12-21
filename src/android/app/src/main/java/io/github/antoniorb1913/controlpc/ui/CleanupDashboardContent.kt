package io.github.antoniorb1913.controlpc.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import io.github.antoniorb1913.controlpc.R
import io.github.antoniorb1913.controlpc.cleanup.CleanupFailureKind
import io.github.antoniorb1913.controlpc.cleanup.CleanupUiState
import io.github.antoniorb1913.controlpc.ui.theme.ControlPcColors

@Composable
internal fun CleanupDashboardContent(
    state: CleanupUiState,
    modifier: Modifier = Modifier,
) {
    val preview = state.preview
    when {
        state.permissionMissing ->
            CleanupCardMessage(
                label = stringResource(R.string.cleanup_dashboard_permission),
                description = stringResource(R.string.cleanup_dashboard_permission_detail),
                accent = ControlPcColors.Warning,
                labelStyle = MaterialTheme.typography.titleMedium,
                modifier = modifier,
            )

        !state.networkAvailable || state.error?.kind == CleanupFailureKind.Network ->
            CleanupCardMessage(
                label = stringResource(R.string.cleanup_dashboard_network),
                description = stringResource(R.string.cleanup_dashboard_network_detail),
                accent = ControlPcColors.Warning,
                labelStyle = MaterialTheme.typography.titleMedium,
                modifier = modifier,
            )

        state.error != null && preview == null ->
            CleanupCardMessage(
                label = stringResource(R.string.cleanup_dashboard_error),
                description = stringResource(R.string.cleanup_dashboard_error_detail),
                accent = ControlPcColors.Error,
                labelStyle = MaterialTheme.typography.titleMedium,
                modifier = modifier,
            )

        preview == null ->
            CleanupCardMessage(
                label = stringResource(R.string.cleanup_dashboard_loading),
                description = stringResource(R.string.cleanup_dashboard_loading_detail),
                accent = ControlPcColors.Violet,
                labelStyle = MaterialTheme.typography.titleMedium,
                modifier = modifier,
            )

        preview.isEmpty ->
            CleanupCardMessage(
                label = stringResource(R.string.cleanup_dashboard_empty),
                description = stringResource(R.string.cleanup_dashboard_empty_detail),
                accent = ControlPcColors.Violet,
                labelStyle = MaterialTheme.typography.titleMedium,
                modifier = modifier,
            )

        else ->
            CleanupCardMessage(
                label = formatTransferSize(preview.totalBytes),
                description = stringResource(R.string.cleanup_dashboard_reclaim),
                accent = ControlPcColors.Violet,
                labelStyle = MaterialTheme.typography.headlineSmall,
                modifier = modifier,
            )
    }
}

@Composable
private fun CleanupCardMessage(
    label: String,
    description: String,
    accent: androidx.compose.ui.graphics.Color,
    labelStyle: TextStyle,
    modifier: Modifier,
) {
    DashboardCardPreview(
        accent = accent,
        label = label,
        description = description,
        labelStyle = labelStyle,
        illustration = { artModifier ->
            CleanupIllustration(artModifier, ControlPcColors.Violet)
        },
        modifier = modifier,
    )
}
