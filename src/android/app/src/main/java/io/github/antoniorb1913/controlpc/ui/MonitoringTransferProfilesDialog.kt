package io.github.antoniorb1913.controlpc.ui

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import io.github.antoniorb1913.controlpc.R
import io.github.antoniorb1913.controlpc.ui.theme.ControlPcColors

@Composable
internal fun MonitoringTransferProfilesDialog(
    onExport: () -> Unit,
    onImport: () -> Unit,
    onDismiss: () -> Unit,
) {
    InteriorAlertDialog(
        onDismissRequest = onDismiss,
        accent = ControlPcColors.MonitorAccent,
        title = { Text(stringResource(R.string.monitoring_transfer_title)) },
        text = { Text(stringResource(R.string.monitoring_transfer_text)) },
        confirmButton = {
            InteriorTextButton(
                text = stringResource(R.string.monitoring_export_profiles),
                onClick = onExport,
                accent = ControlPcColors.MonitorAccent,
                compact = true,
                modifier = Modifier.testTag("monitoring-export-profiles"),
            )
        },
        dismissButton = {
            InteriorTextButton(
                text = stringResource(R.string.monitoring_import_profiles),
                onClick = onImport,
                accent = ControlPcColors.MonitorAccent,
                compact = true,
                modifier = Modifier.testTag("monitoring-import-profiles"),
            )
        },
    )
}
