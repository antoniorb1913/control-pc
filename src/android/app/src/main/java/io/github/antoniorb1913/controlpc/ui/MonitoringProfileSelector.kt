package io.github.antoniorb1913.controlpc.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
    modifier: Modifier = Modifier,
) {
    Column(
        modifier =
            modifier
                .clip(RoundedCornerShape(SIDEBAR_CORNER_RADIUS))
                .background(Color.White.copy(alpha = SIDEBAR_BACKGROUND_ALPHA))
                .padding(SIDEBAR_PADDING),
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
        TextButton(
            onClick = onAddProfile,
            enabled = canAddProfile,
            modifier =
                Modifier
                    .fillMaxWidth()
                    .testTag("monitoring-add-profile"),
        ) {
            Text("+ ${stringResource(R.string.monitoring_new_profile)}")
        }
    }
}

@Composable
internal fun MonitoringProfileStrip(
    profiles: List<MonitoringProfile>,
    selectedProfileId: String?,
    canAddProfile: Boolean,
    onSelectProfile: (String) -> Unit,
    onAddProfile: () -> Unit,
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
        TextButton(
            onClick = onAddProfile,
            enabled = canAddProfile,
            modifier = Modifier.testTag("monitoring-add-profile"),
        ) {
            Text("+ ${stringResource(R.string.monitoring_new_profile)}")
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
    val shape = RoundedCornerShape(PROFILE_ITEM_CORNER_RADIUS)
    Box(
        modifier =
            modifier
                .testTag("monitoring-profile-$profileId")
                .clip(shape)
                .background(
                    if (selected) {
                        Color.White.copy(alpha = SELECTED_PROFILE_BACKGROUND_ALPHA)
                    } else {
                        Color.Transparent
                    },
                ).border(
                    width = PROFILE_ITEM_BORDER_WIDTH,
                    color =
                        if (selected) {
                            ControlPcColors.Cyan.copy(alpha = SELECTED_PROFILE_BORDER_ALPHA)
                        } else {
                            Color.White.copy(alpha = UNSELECTED_PROFILE_BORDER_ALPHA)
                        },
                    shape = shape,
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

private val SIDEBAR_CORNER_RADIUS = 14.dp
private val SIDEBAR_PADDING = 10.dp
private val PROFILE_LIST_GAP = 8.dp
private val PROFILE_ITEM_GAP = 6.dp
private val PROFILE_ITEM_CORNER_RADIUS = 10.dp
private val PROFILE_ITEM_BORDER_WIDTH = 1.dp
private val PROFILE_ITEM_HORIZONTAL_PADDING = 10.dp
private val PROFILE_ITEM_VERTICAL_PADDING = 8.dp
private const val SIDEBAR_BACKGROUND_ALPHA = 0.04f
private const val SELECTED_PROFILE_BACKGROUND_ALPHA = 0.10f
private const val SELECTED_PROFILE_BORDER_ALPHA = 0.55f
private const val UNSELECTED_PROFILE_BORDER_ALPHA = 0.10f
