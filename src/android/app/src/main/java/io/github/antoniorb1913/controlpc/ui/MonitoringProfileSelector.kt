package io.github.antoniorb1913.controlpc.ui

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.antoniorb1913.controlpc.R
import io.github.antoniorb1913.controlpc.monitoring.MonitoringProfile
import io.github.antoniorb1913.controlpc.ui.theme.ControlPcColors

@Composable
internal fun MonitoringProfileSidebar(
    profiles: List<MonitoringProfile>,
    selectedProfileId: String?,
    canAddProfile: Boolean,
    onSelectProfile: (String) -> Unit,
    onAddProfile: () -> Unit,
    onTransferProfiles: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier =
            modifier
                .interiorGlassPanel(
                    accent = ControlPcColors.MonitorAccent,
                    cornerRadius = SIDEBAR_CORNER_RADIUS,
                ).padding(SIDEBAR_PADDING),
        verticalArrangement = Arrangement.spacedBy(PROFILE_LIST_GAP),
    ) {
        Text(
            text = stringResource(R.string.monitoring_profiles),
            style = MaterialTheme.typography.labelLarge,
            color = ControlPcColors.TextSecondary,
        )
        Column(
            modifier = Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(PROFILE_ITEM_GAP),
        ) {
            profiles.forEach { profile ->
                MonitoringProfileItem(
                    profileId = profile.id,
                    name = profile.name,
                    selected = profile.id == selectedProfileId,
                    onClick = { onSelectProfile(profile.id) },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
        InteriorTextButton(
            text = "+ ${stringResource(R.string.monitoring_new_profile)}",
            onClick = onAddProfile,
            accent = ControlPcColors.MonitorAccent,
            enabled = canAddProfile,
            modifier =
                Modifier
                    .fillMaxWidth()
                    .testTag("monitoring-add-profile"),
        )
        InteriorTextButton(
            text = stringResource(R.string.monitoring_transfer_profiles),
            onClick = onTransferProfiles,
            accent = ControlPcColors.MonitorAccent,
            compact = true,
            modifier =
                Modifier
                    .fillMaxWidth()
                    .testTag("monitoring-transfer-profiles"),
        )
    }
}

@Composable
internal fun MonitoringProfileStrip(
    profiles: List<MonitoringProfile>,
    selectedProfileId: String?,
    canAddProfile: Boolean,
    canDeleteProfile: Boolean,
    onSelectProfile: (String) -> Unit,
    onAddProfile: () -> Unit,
    onTransferProfiles: () -> Unit,
    onRenameProfile: () -> Unit,
    onDeleteProfile: () -> Unit,
    onOpenHistory: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(PROFILE_STRIP_LABEL_GAP),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.monitoring_profiles),
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.labelLarge,
                color = ControlPcColors.TextSecondary,
            )
            MonitoringProfileOptionsMenu(
                onTransferProfiles = onTransferProfiles,
                onOpenHistory = onOpenHistory,
            )
        }
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(PROFILE_ITEM_GAP),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            profiles.forEach { profile ->
                MonitoringProfileItem(
                    profileId = profile.id,
                    name = profile.name,
                    selected = profile.id == selectedProfileId,
                    onClick = { onSelectProfile(profile.id) },
                )
            }
            MonitoringProfileAddButton(
                enabled = canAddProfile,
                onClick = onAddProfile,
            )
        }
        MonitoringProfileActionsRow(
            canDeleteProfile = canDeleteProfile,
            onRenameProfile = onRenameProfile,
            onDeleteProfile = onDeleteProfile,
        )
    }
}

@Composable
private fun MonitoringProfileActionsRow(
    canDeleteProfile: Boolean,
    onRenameProfile: () -> Unit,
    onDeleteProfile: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(PROFILE_ACTION_GAP),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        InteriorTextButton(
            text = stringResource(R.string.monitoring_profile_rename),
            onClick = onRenameProfile,
            accent = ControlPcColors.MonitorAccent,
            compact = true,
            modifier = Modifier.testTag("monitoring-rename-profile"),
        )
        if (canDeleteProfile) {
            InteriorTextButton(
                text = stringResource(R.string.monitoring_profile_delete),
                onClick = onDeleteProfile,
                accent = ControlPcColors.Error,
                compact = true,
                modifier = Modifier.testTag("monitoring-delete-profile"),
            )
        }
    }
}

@Composable
private fun MonitoringProfileAddButton(
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val newProfileLabel = stringResource(R.string.monitoring_new_profile)
    val shape = RoundedCornerShape(PROFILE_ADD_BUTTON_CORNER_RADIUS)
    Box(
        modifier =
            modifier
                .size(width = PROFILE_ADD_BUTTON_WIDTH, height = PROFILE_ADD_BUTTON_TOUCH_HEIGHT)
                .testTag("monitoring-add-profile")
                .clickable(
                    enabled = enabled,
                    onClick = onClick,
                ).semantics { contentDescription = newProfileLabel },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier =
                Modifier
                    .size(width = PROFILE_ADD_BUTTON_WIDTH, height = PROFILE_ADD_BUTTON_HEIGHT)
                    .clip(shape)
                    .border(
                        PROFILE_ADD_BUTTON_BORDER_WIDTH,
                        ControlPcColors.MonitorAccent.copy(alpha = if (enabled) 0.55f else 0.20f),
                        shape,
                    ),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "+",
                style = MaterialTheme.typography.titleLarge,
                color =
                    if (enabled) {
                        ControlPcColors.MonitorAccent
                    } else {
                        ControlPcColors.TextSecondary.copy(alpha = 0.45f)
                    },
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun MonitoringProfileOptionsMenu(
    onTransferProfiles: () -> Unit,
    onOpenHistory: () -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        InteriorTextButton(
            text = stringResource(R.string.monitoring_options),
            onClick = { expanded = true },
            accent = ControlPcColors.MonitorAccent,
            compact = true,
            modifier = Modifier.testTag("monitoring-options"),
        )
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
        ) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.history_title)) },
                onClick = {
                    expanded = false
                    onOpenHistory()
                },
                modifier = Modifier.testTag("monitoring-history"),
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.monitoring_transfer_profiles)) },
                onClick = {
                    expanded = false
                    onTransferProfiles()
                },
                modifier = Modifier.testTag("monitoring-transfer-profiles"),
            )
        }
    }
}

@Composable
private fun MonitoringProfileItem(
    profileId: String,
    name: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier =
            modifier
                .testTag("monitoring-profile-$profileId")
                .interiorGlassChip(
                    accent =
                        if (selected) {
                            ControlPcColors.MonitorAccent
                        } else {
                            UNSELECTED_PROFILE_ACCENT
                        },
                    selected = selected,
                    cornerRadius = PROFILE_ITEM_CORNER_RADIUS,
                ).clickable(onClick = onClick)
                .padding(horizontal = PROFILE_ITEM_HORIZONTAL_PADDING, vertical = PROFILE_ITEM_VERTICAL_PADDING),
    ) {
        Text(
            text = name,
            style = MaterialTheme.typography.bodyMedium,
            color = if (selected) ControlPcColors.TextPrimary else ControlPcColors.TextSecondary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

private val SIDEBAR_CORNER_RADIUS = 18.dp
private val SIDEBAR_PADDING = 10.dp
private val PROFILE_LIST_GAP = 8.dp
private val PROFILE_ITEM_GAP = 6.dp
private val PROFILE_ACTION_GAP = 8.dp
private val PROFILE_STRIP_LABEL_GAP = 10.dp
private val PROFILE_ADD_BUTTON_WIDTH = 48.dp
private val PROFILE_ADD_BUTTON_HEIGHT = 36.dp
private val PROFILE_ADD_BUTTON_TOUCH_HEIGHT = 48.dp
private val PROFILE_ADD_BUTTON_CORNER_RADIUS = 16.dp
private val PROFILE_ADD_BUTTON_BORDER_WIDTH = 1.dp
private val PROFILE_ITEM_CORNER_RADIUS = 10.dp
private val PROFILE_ITEM_HORIZONTAL_PADDING = 10.dp
private val PROFILE_ITEM_VERTICAL_PADDING = 8.dp
private val UNSELECTED_PROFILE_ACCENT = Color(0xFF5B718F)
