package io.github.antoniorb1913.controlpc.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.antoniorb1913.controlpc.R
import io.github.antoniorb1913.controlpc.alerts.AlertWatchError
import io.github.antoniorb1913.controlpc.ui.theme.ControlPcColors

@Composable
internal fun SettingsScreen(
    state: ControlPcUiState,
    onBack: () -> Unit,
    onOpenConnection: () -> Unit,
    onOpenAndroidSettings: () -> Unit,
    onOpenBatterySettings: () -> Unit,
    onAlertWatchToggle: (Boolean) -> Unit,
    onRequestNotifications: () -> Unit,
    onShowSystemBarsToggle: (Boolean) -> Unit,
    onKeepScreenOnToggle: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier.fillMaxSize()) {
        InteriorBackdrop(
            accent = ControlPcColors.DashboardBlue,
            modifier = Modifier.fillMaxSize(),
        )
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .safeDrawingPadding()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
        ) {
            SectionHeader(
                title = stringResource(R.string.settings_title),
                onBack = onBack,
                accent = ControlPcColors.DashboardBlue,
            )
            PortraitHeaderSpacing()
            SettingsEntries(
                state = state,
                onOpenConnection = onOpenConnection,
                onOpenAndroidSettings = onOpenAndroidSettings,
                onOpenBatterySettings = onOpenBatterySettings,
                onAlertWatchToggle = onAlertWatchToggle,
                onRequestNotifications = onRequestNotifications,
                onShowSystemBarsToggle = onShowSystemBarsToggle,
                onKeepScreenOnToggle = onKeepScreenOnToggle,
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(top = 12.dp),
            )
        }
    }
}

@Composable
private fun SettingsEntries(
    state: ControlPcUiState,
    onOpenConnection: () -> Unit,
    onOpenAndroidSettings: () -> Unit,
    onOpenBatterySettings: () -> Unit,
    onAlertWatchToggle: (Boolean) -> Unit,
    onRequestNotifications: () -> Unit,
    onShowSystemBarsToggle: (Boolean) -> Unit,
    onKeepScreenOnToggle: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SettingsEntry(
            title = stringResource(R.string.settings_connection_title),
            subtitle = settingsConnectionSubtitle(state),
            accent = ControlPcColors.Teal,
            onClick = onOpenConnection,
            modifier = Modifier.fillMaxWidth().widthIn(max = 680.dp),
        )
        SettingsAlertsEntry(
            state = state,
            onAlertWatchToggle = onAlertWatchToggle,
            onRequestNotifications = onRequestNotifications,
            onOpenBatterySettings = onOpenBatterySettings,
            modifier = Modifier.fillMaxWidth().widthIn(max = 680.dp),
        )
        SettingsDisplayEntry(
            showSystemBars = state.showSystemBars,
            onShowSystemBarsToggle = onShowSystemBarsToggle,
            modifier = Modifier.fillMaxWidth().widthIn(max = 680.dp),
        )
        SettingsDashboardEntry(
            keepScreenOn = state.keepScreenOn,
            onKeepScreenOnToggle = onKeepScreenOnToggle,
            modifier = Modifier.fillMaxWidth().widthIn(max = 680.dp),
        )
        SettingsEntry(
            title = stringResource(R.string.settings_android_title),
            subtitle = stringResource(R.string.settings_android_subtitle),
            accent = ControlPcColors.Cyan,
            onClick = onOpenAndroidSettings,
            modifier = Modifier.fillMaxWidth().widthIn(max = 680.dp),
        )
    }
}

@Composable
private fun SettingsDashboardEntry(
    keepScreenOn: Boolean,
    onKeepScreenOnToggle: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val switchLabel = stringResource(R.string.settings_dashboard_keep_screen_on)

    Box(
        modifier =
            modifier
                .interiorGlassPanel(
                    accent = ControlPcColors.Warning,
                    cornerRadius = SETTINGS_ITEM_RADIUS,
                ).padding(SETTINGS_ITEM_PADDING),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = stringResource(R.string.settings_dashboard_title),
                style = MaterialTheme.typography.titleMedium,
                color = ControlPcColors.TextPrimary,
            )
            Text(
                text = stringResource(R.string.settings_dashboard_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = ControlPcColors.TextSecondary,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = switchLabel,
                    style = MaterialTheme.typography.titleSmall,
                    color = ControlPcColors.TextPrimary,
                    modifier = Modifier.weight(1f),
                )
                Switch(
                    checked = keepScreenOn,
                    onCheckedChange = onKeepScreenOnToggle,
                    colors =
                        SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = ControlPcColors.Warning.copy(alpha = 0.78f),
                            uncheckedThumbColor = ControlPcColors.TextSecondary,
                            uncheckedTrackColor = ControlPcColors.SurfaceHigh,
                            uncheckedBorderColor = ControlPcColors.Border,
                        ),
                    modifier =
                        Modifier.semantics {
                            contentDescription = switchLabel
                        },
                )
            }
        }
    }
}

@Composable
private fun SettingsDisplayEntry(
    showSystemBars: Boolean,
    onShowSystemBarsToggle: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val switchLabel = stringResource(R.string.settings_display_show_system_bars)

    Box(
        modifier =
            modifier
                .interiorGlassPanel(
                    accent = ControlPcColors.Cyan,
                    cornerRadius = SETTINGS_ITEM_RADIUS,
                ).padding(SETTINGS_ITEM_PADDING),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = stringResource(R.string.settings_display_title),
                style = MaterialTheme.typography.titleMedium,
                color = ControlPcColors.TextPrimary,
            )
            Text(
                text = stringResource(R.string.settings_display_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = ControlPcColors.TextSecondary,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = switchLabel,
                    style = MaterialTheme.typography.titleSmall,
                    color = ControlPcColors.TextPrimary,
                    modifier = Modifier.weight(1f),
                )
                Switch(
                    checked = showSystemBars,
                    onCheckedChange = onShowSystemBarsToggle,
                    colors =
                        SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = ControlPcColors.Cyan.copy(alpha = 0.78f),
                            uncheckedThumbColor = ControlPcColors.TextSecondary,
                            uncheckedTrackColor = ControlPcColors.SurfaceHigh,
                            uncheckedBorderColor = ControlPcColors.Border,
                        ),
                    modifier =
                        Modifier.semantics {
                            contentDescription = switchLabel
                        },
                )
            }
        }
    }
}

@Composable
private fun settingsConnectionSubtitle(state: ControlPcUiState): String =
    state.pairing
        ?.let { stringResource(R.string.settings_connection_linked_format, it.pcName) }
        ?: stringResource(R.string.settings_connection_subtitle)

@Suppress("LongMethod")
@Composable
private fun SettingsAlertsEntry(
    state: ControlPcUiState,
    onAlertWatchToggle: (Boolean) -> Unit,
    onRequestNotifications: () -> Unit,
    onOpenBatterySettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val switchLabel = stringResource(R.string.settings_alerts_watch_title)
    val canMonitor = state.pairing?.permissions?.contains("monitor") == true
    val canWatchByPermission =
        canMonitor && state.notificationsEnabled && state.localNetworkPermissionGranted
    val switchEnabled = state.alertWatchEnabled || canWatchByPermission
    val subtitleResource =
        when {
            !canMonitor -> R.string.settings_alerts_monitor_required
            !state.localNetworkPermissionGranted -> R.string.settings_alerts_local_network_required
            !state.notificationsEnabled -> R.string.settings_alerts_notifications_required
            state.alertWatchEnabled -> R.string.settings_alerts_on_subtitle
            else -> R.string.settings_alerts_off_subtitle
        }

    Box(
        modifier =
            modifier
                .interiorGlassPanel(
                    accent = ControlPcColors.Warning,
                    cornerRadius = SETTINGS_ITEM_RADIUS,
                ).padding(SETTINGS_ITEM_PADDING),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.Top,
            ) {
                Box(
                    modifier =
                        Modifier
                            .padding(top = 5.dp)
                            .size(10.dp)
                            .background(ControlPcColors.Warning, CircleShape),
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = stringResource(R.string.settings_alerts_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = ControlPcColors.TextPrimary,
                    )
                    Text(
                        text = stringResource(subtitleResource),
                        style = MaterialTheme.typography.bodySmall,
                        color = ControlPcColors.TextSecondary,
                    )
                }
            }

            if (!state.notificationsEnabled) {
                InteriorTextButton(
                    text = stringResource(R.string.settings_alerts_allow_notifications),
                    onClick = onRequestNotifications,
                    accent = ControlPcColors.Warning,
                    compact = true,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = switchLabel,
                    style = MaterialTheme.typography.titleSmall,
                    color = ControlPcColors.TextPrimary,
                )
                Switch(
                    checked = state.alertWatchEnabled,
                    onCheckedChange = onAlertWatchToggle,
                    enabled = switchEnabled,
                    colors =
                        SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = ControlPcColors.Warning.copy(alpha = 0.78f),
                            uncheckedThumbColor = ControlPcColors.TextSecondary,
                            uncheckedTrackColor = ControlPcColors.SurfaceHigh,
                            uncheckedBorderColor = ControlPcColors.Border,
                        ),
                    modifier =
                        Modifier.semantics {
                            contentDescription = switchLabel
                        },
                )
            }

            state.alertWatchError?.let { error ->
                Text(
                    text = alertWatchErrorText(error),
                    style = MaterialTheme.typography.bodySmall,
                    color = ControlPcColors.Error,
                )
            }

            if (state.alertWatchEnabled) {
                Text(
                    text = stringResource(R.string.settings_alerts_background_guidance),
                    style = MaterialTheme.typography.bodySmall,
                    color = ControlPcColors.TextSecondary,
                )
                if (state.batteryOptimizationIgnored) {
                    Text(
                        text = stringResource(R.string.settings_alerts_background_allowed),
                        style = MaterialTheme.typography.bodySmall,
                        color = ControlPcColors.Teal,
                    )
                } else {
                    InteriorTextButton(
                        text = stringResource(R.string.settings_alerts_allow_background),
                        onClick = onOpenBatterySettings,
                        accent = ControlPcColors.Warning,
                        compact = true,
                    )
                }
                Text(
                    text = stringResource(R.string.settings_alerts_background_manufacturer_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = ControlPcColors.TextSecondary,
                )
            }
        }
    }
}

@Composable
private fun alertWatchErrorText(error: AlertWatchError): String =
    stringResource(
        when (error) {
            AlertWatchError.MissingPairing -> R.string.settings_alerts_error_pairing
            AlertWatchError.MissingMonitorPermission -> R.string.settings_alerts_error_monitor
            AlertWatchError.NotificationsDisabled -> R.string.settings_alerts_error_notifications
            AlertWatchError.LocalNetworkPermission -> R.string.settings_alerts_error_local_network
            AlertWatchError.SecureConnection -> R.string.settings_alerts_error_secure_connection
            AlertWatchError.Unauthorized -> R.string.settings_alerts_error_unauthorized
            AlertWatchError.Forbidden -> R.string.settings_alerts_error_forbidden
            AlertWatchError.StartFailed -> R.string.settings_alerts_error_start
        },
    )

@Composable
private fun SettingsEntry(
    title: String,
    subtitle: String,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier =
            modifier
                .interiorGlassPanel(
                    accent = accent,
                    cornerRadius = SETTINGS_ITEM_RADIUS,
                ).clickable(
                    onClickLabel = title,
                    onClick = onClick,
                ).padding(SETTINGS_ITEM_PADDING),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Box(
                modifier =
                    Modifier
                        .padding(top = 5.dp)
                        .size(10.dp)
                        .background(accent, CircleShape),
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = ControlPcColors.TextPrimary,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = ControlPcColors.TextSecondary,
                )
            }
        }
    }
}

private val SETTINGS_ITEM_RADIUS = 22.dp
private val SETTINGS_ITEM_PADDING = 18.dp
