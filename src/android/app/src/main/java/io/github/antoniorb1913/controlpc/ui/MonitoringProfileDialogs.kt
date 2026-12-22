@file:Suppress("LongMethod")

package io.github.antoniorb1913.controlpc.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.antoniorb1913.controlpc.R
import io.github.antoniorb1913.controlpc.monitoring.MONITORING_MAX_PROFILES
import io.github.antoniorb1913.controlpc.monitoring.MonitoringProfile
import io.github.antoniorb1913.controlpc.monitoring.isValidMonitoringProfileName
import io.github.antoniorb1913.controlpc.ui.theme.ControlPcColors
import java.util.Locale

@Composable
internal fun MonitoringAddProfileDialog(
    profiles: List<MonitoringProfile>,
    onAdd: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val defaultProfileNumber = profiles.size + 1
    val defaultName = stringResource(R.string.monitoring_profile_add_default, defaultProfileNumber)
    MonitoringProfileNameDialog(
        title = stringResource(R.string.monitoring_profile_add_title),
        initialName = defaultName,
        confirmLabel = stringResource(R.string.monitoring_profile_create),
        profiles = profiles,
        limitReached = profiles.size >= MONITORING_MAX_PROFILES,
        onConfirm = onAdd,
        onDismiss = onDismiss,
    )
}

@Composable
internal fun MonitoringRenameProfileDialog(
    profile: MonitoringProfile,
    profiles: List<MonitoringProfile>,
    onRename: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    MonitoringProfileNameDialog(
        title = stringResource(R.string.monitoring_profile_rename_title),
        initialName = profile.name,
        confirmLabel = stringResource(R.string.monitoring_profile_save),
        profiles = profiles.filterNot { it.id == profile.id },
        limitReached = false,
        onConfirm = onRename,
        onDismiss = onDismiss,
    )
}

@Composable
private fun MonitoringProfileNameDialog(
    title: String,
    initialName: String,
    confirmLabel: String,
    profiles: List<MonitoringProfile>,
    limitReached: Boolean,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by remember { mutableStateOf(initialName) }
    val trimmed = name.trim()
    val nameTaken =
        remember(profiles) {
            profiles.map { it.name.trim().lowercase(Locale.ROOT) }.toSet()
        }.contains(trimmed.lowercase(Locale.ROOT))
    val errorText =
        when {
            !isValidMonitoringProfileName(trimmed) -> stringResource(R.string.monitoring_profile_name_error)
            nameTaken -> stringResource(R.string.monitoring_profile_name_duplicate)
            limitReached -> stringResource(R.string.monitoring_profile_limit)

            else -> null
        }

    InteriorAlertDialog(
        accent = ControlPcColors.MonitorAccent,
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    modifier = Modifier.testTag("monitoring-profile-name"),
                    label = { Text(stringResource(R.string.monitoring_profile_name)) },
                    singleLine = true,
                    isError = errorText != null,
                    shape = RoundedCornerShape(14.dp),
                    colors = interiorTextFieldColors(ControlPcColors.MonitorAccent),
                )
                if (errorText != null) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = errorText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        },
        confirmButton = {
            InteriorTextButton(
                text = confirmLabel,
                onClick = { onConfirm(trimmed) },
                accent = ControlPcColors.MonitorAccent,
                enabled = errorText == null,
                compact = true,
                modifier = Modifier.testTag("monitoring-confirm-profile-name"),
            )
        },
        dismissButton = {
            InteriorTextButton(
                text = stringResource(R.string.cancel),
                onClick = onDismiss,
                accent = ControlPcColors.TextSecondary,
                compact = true,
            )
        },
    )
}

@Composable
internal fun MonitoringDeleteProfileDialog(
    profileName: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    InteriorAlertDialog(
        accent = ControlPcColors.MonitorAccent,
        onDismissRequest = onDismiss,
        title = {
            Text(stringResource(R.string.monitoring_profile_delete_title, profileName))
        },
        text = { Text(stringResource(R.string.monitoring_profile_delete_text)) },
        confirmButton = {
            InteriorTextButton(
                text = stringResource(R.string.monitoring_profile_delete),
                onClick = onConfirm,
                accent = ControlPcColors.Error,
                compact = true,
                modifier = Modifier.testTag("monitoring-confirm-delete-profile"),
            )
        },
        dismissButton = {
            InteriorTextButton(
                text = stringResource(R.string.cancel),
                onClick = onDismiss,
                accent = ControlPcColors.TextSecondary,
                compact = true,
            )
        },
    )
}
