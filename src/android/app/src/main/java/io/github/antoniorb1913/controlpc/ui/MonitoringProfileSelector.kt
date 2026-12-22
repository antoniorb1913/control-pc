package io.github.antoniorb1913.controlpc.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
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
    onSelectProfile: (String) -> Unit,
    onAddProfile: () -> Unit,
    onTransferProfiles: () -> Unit,
) {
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
        InteriorTextButton(
            text = "+ ${stringResource(R.string.monitoring_new_profile)}",
            onClick = onAddProfile,
            accent = ControlPcColors.MonitorAccent,
            enabled = canAddProfile,
            modifier = Modifier.testTag("monitoring-add-profile"),
        )
        InteriorTextButton(
            text = stringResource(R.string.monitoring_transfer_profiles),
            onClick = onTransferProfiles,
            accent = ControlPcColors.MonitorAccent,
            compact = true,
            modifier = Modifier.testTag("monitoring-transfer-profiles"),
        )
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
private val PROFILE_ITEM_CORNER_RADIUS = 10.dp
private val PROFILE_ITEM_HORIZONTAL_PADDING = 10.dp
private val PROFILE_ITEM_VERTICAL_PADDING = 8.dp
private val UNSELECTED_PROFILE_ACCENT = Color(0xFF5B718F)
