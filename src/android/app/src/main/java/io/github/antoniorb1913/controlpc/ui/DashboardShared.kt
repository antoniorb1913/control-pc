package io.github.antoniorb1913.controlpc.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import io.github.antoniorb1913.controlpc.R
import io.github.antoniorb1913.controlpc.dashboard.DashboardVolume
import io.github.antoniorb1913.controlpc.dashboard.dashboardVolumeDriveLetter
import java.util.Locale

@Composable
internal fun dashboardGroupLabel(groupId: String): String {
    val normalized = groupId.lowercase(Locale.ROOT)
    return when {
        normalized == "cpu" -> stringResource(R.string.dashboard_group_cpu)
        normalized == "memory" -> stringResource(R.string.dashboard_group_memory)
        normalized == "motherboard" -> stringResource(R.string.dashboard_group_motherboard)
        normalized == "network" -> stringResource(R.string.dashboard_group_network)
        normalized == "storage" -> stringResource(R.string.dashboard_group_storage)
        normalized.startsWith("gpu") -> stringResource(R.string.dashboard_group_gpu)
        else -> groupId.replace('_', ' ').replaceFirstChar { it.uppercase(Locale.ROOT) }
    }
}

@Composable
internal fun dashboardVolumeTitle(
    volume: DashboardVolume?,
    reference: String,
): String {
    val title =
        if (volume != null) {
            val driveLetter = volume.driveLetter.ifBlank { dashboardVolumeDriveLetter(volume.id) ?: "" }
            val label = volume.label.trim()
            when {
                driveLetter.isNotEmpty() && label.isNotEmpty() -> {
                    stringResource(R.string.dashboard_volume_editor_title_format, driveLetter, label)
                }

                driveLetter.isNotEmpty() -> driveLetter
                else -> stringResource(R.string.dashboard_volume_fallback)
            }
        } else {
            dashboardVolumeDriveLetter(reference) ?: stringResource(R.string.dashboard_volume_fallback)
        }

    return title
}
