package io.github.antoniorb1913.controlpc.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.antoniorb1913.controlpc.R
import io.github.antoniorb1913.controlpc.ui.theme.ControlPcColors

@Composable
internal fun AppHeader() {
    Column {
        Text(
            text = stringResource(R.string.app_name),
            style = MaterialTheme.typography.headlineMedium,
            color = ControlPcColors.TextPrimary,
        )
        Text(
            text = stringResource(R.string.home_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = ControlPcColors.TextSecondary,
        )
    }
}

@Composable
internal fun LoadingCard() {
    Card(
        modifier =
            Modifier
                .fillMaxWidth()
                .interiorGlassPanel(
                    accent = ControlPcColors.MonitorAccent,
                    cornerRadius = PERMISSION_CARD_CORNER_RADIUS,
                ),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
        shape = RoundedCornerShape(PERMISSION_CARD_CORNER_RADIUS),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            CircularProgressIndicator(
                modifier = Modifier.size(28.dp),
                color = ControlPcColors.MonitorAccent,
            )
            Text(text = stringResource(R.string.loading))
        }
    }
}

@Composable
internal fun NoticeCard(
    message: String,
    onDismiss: () -> Unit,
) {
    Card(
        modifier =
            Modifier
                .fillMaxWidth()
                .interiorGlassPanel(
                    accent = ControlPcColors.Error,
                    cornerRadius = PERMISSION_CARD_CORNER_RADIUS,
                ),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
        shape = RoundedCornerShape(PERMISSION_CARD_CORNER_RADIUS),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = stringResource(R.string.notice_title),
                style = MaterialTheme.typography.titleMedium,
                color = ControlPcColors.Error,
            )
            Text(
                text = message,
                modifier = Modifier.padding(top = 4.dp),
                color = ControlPcColors.TextSecondary,
            )
            InteriorTextButton(
                text = stringResource(R.string.dismiss),
                onClick = onDismiss,
                accent = ControlPcColors.TextSecondary,
                compact = true,
            )
        }
    }
}

@Composable
internal fun PermissionCard(
    title: String,
    message: String,
    primaryLabel: String?,
    onPrimary: (() -> Unit)?,
    onOpenSettings: () -> Unit,
) {
    Card(
        modifier =
            Modifier
                .fillMaxWidth()
                .interiorGlassPanel(
                    accent = ControlPcColors.Warning,
                    cornerRadius = PERMISSION_CARD_CORNER_RADIUS,
                ),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
        shape = RoundedCornerShape(PERMISSION_CARD_CORNER_RADIUS),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = ControlPcColors.TextPrimary,
            )
            Text(
                text = message,
                modifier = Modifier.padding(top = 4.dp),
                color = ControlPcColors.TextSecondary,
            )

            if (primaryLabel != null && onPrimary != null) {
                InteriorPrimaryButton(
                    text = primaryLabel,
                    onClick = onPrimary,
                    accent = ControlPcColors.DashboardBlue,
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(top = 12.dp),
                )
            }

            InteriorTextButton(
                text = stringResource(R.string.open_settings),
                onClick = onOpenSettings,
                accent = ControlPcColors.DashboardBlue,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

private val PERMISSION_CARD_CORNER_RADIUS = 20.dp

@Composable
internal fun PermissionNotices(
    state: ControlPcUiState,
    cameraPermissionDenied: Boolean,
    onRequestLocalNetwork: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    if (!state.localNetworkPermissionGranted) {
        PermissionCard(
            title = stringResource(R.string.local_network_title),
            message = stringResource(R.string.local_network_explanation),
            primaryLabel = stringResource(R.string.local_network_allow),
            onPrimary = onRequestLocalNetwork,
            onOpenSettings = onOpenSettings,
        )
    }

    if (cameraPermissionDenied) {
        PermissionCard(
            title = stringResource(R.string.camera_permission_title),
            message = stringResource(R.string.camera_permission_denied),
            primaryLabel = null,
            onPrimary = null,
            onOpenSettings = onOpenSettings,
        )
    }
}
