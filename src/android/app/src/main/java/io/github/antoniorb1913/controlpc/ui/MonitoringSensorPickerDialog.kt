package io.github.antoniorb1913.controlpc.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import io.github.antoniorb1913.controlpc.R
import io.github.antoniorb1913.controlpc.monitoring.SensorTreeGroup
import io.github.antoniorb1913.controlpc.monitoring.buildSensorTree
import io.github.antoniorb1913.controlpc.protocol.v1.SensorDescriptor
import io.github.antoniorb1913.controlpc.ui.theme.ControlPcColors
import java.util.Locale

@Composable
internal fun MonitoringSensorPickerDialog(
    title: String,
    sensors: List<SensorDescriptor>,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var query by remember { mutableStateOf("") }
    var expandedGroupIds by remember { mutableStateOf(emptySet<String>()) }
    val tree = remember(sensors) { buildSensorTree(sensors) }
    val normalizedQuery = query.trim().lowercase(Locale.ROOT)
    val visibleGroups =
        remember(tree, normalizedQuery) {
            tree.mapNotNull { group ->
                val groupMatches = group.title.lowercase(Locale.ROOT).contains(normalizedQuery)
                val matchingSensors =
                    if (normalizedQuery.isEmpty() || groupMatches) {
                        group.sensors
                    } else {
                        group.sensors.filter { it.name.lowercase(Locale.ROOT).contains(normalizedQuery) }
                    }
                matchingSensors.takeIf { it.isNotEmpty() }?.let { group to it }
            }
        }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            InteriorBackdrop(
                accent = ControlPcColors.MonitorAccent,
                modifier = Modifier.fillMaxSize(),
            )
            Column(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .safeDrawingPadding()
                        .padding(16.dp),
            ) {
                SensorPickerHeader(
                    title = title,
                    query = query,
                    onQueryChange = { query = it },
                    onDismiss = onDismiss,
                )
                SensorPickerBody(
                    sensorsEmpty = sensors.isEmpty(),
                    visibleGroups = visibleGroups,
                    query = normalizedQuery,
                    expandedGroupIds = expandedGroupIds,
                    onToggleExpanded = { id ->
                        expandedGroupIds =
                            if (id in expandedGroupIds) {
                                expandedGroupIds - id
                            } else {
                                expandedGroupIds + id
                            }
                    },
                    onSelect = onSelect,
                    modifier = Modifier.fillMaxWidth().weight(1f).padding(top = 10.dp),
                )
            }
        }
    }
}

@Composable
private fun SensorPickerHeader(
    title: String,
    query: String,
    onQueryChange: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onBackground,
        )
        InteriorTextButton(
            text = stringResource(R.string.cancel),
            onClick = onDismiss,
            accent = ControlPcColors.MonitorAccent,
            compact = true,
        )
    }
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        modifier = Modifier.fillMaxWidth().testTag("monitoring-sensor-search"),
        label = { Text(stringResource(R.string.monitoring_sensor_search)) },
        singleLine = true,
        shape = RoundedCornerShape(14.dp),
        colors = interiorTextFieldColors(ControlPcColors.MonitorAccent),
    )
}

@Composable
private fun SensorPickerBody(
    sensorsEmpty: Boolean,
    visibleGroups: List<Pair<SensorTreeGroup, List<SensorDescriptor>>>,
    query: String,
    expandedGroupIds: Set<String>,
    onToggleExpanded: (String) -> Unit,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    when {
        sensorsEmpty -> {
            Text(
                text = stringResource(R.string.monitoring_sensor_picker_no_data),
                modifier = modifier,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onBackground,
            )
        }

        visibleGroups.isEmpty() -> {
            Text(
                text = stringResource(R.string.monitoring_sensor_picker_empty),
                modifier = modifier,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onBackground,
            )
        }

        else -> {
            LazyColumn(modifier = modifier) {
                visibleGroups.forEach { (group, matchingSensors) ->
                    val expanded = query.isNotEmpty() || group.id in expandedGroupIds
                    item(key = "group-${group.id}") {
                        SensorGroupRow(
                            title =
                                stringResource(
                                    R.string.monitoring_sensor_group_count,
                                    group.title,
                                    matchingSensors.size,
                                ),
                            expanded = expanded,
                            onClick = { onToggleExpanded(group.id) },
                        )
                    }
                    if (expanded) {
                        items(
                            items = matchingSensors,
                            key = { sensor -> "sensor-${sensor.id}" },
                        ) { sensor ->
                            SensorOptionRow(sensor = sensor, onClick = { onSelect(sensor.id) })
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SensorGroupRow(
    title: String,
    expanded: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = if (expanded) "▾" else "▸",
            style = MaterialTheme.typography.titleMedium,
            color = ControlPcColors.MonitorAccent,
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = title,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun SensorOptionRow(
    sensor: SensorDescriptor,
    onClick: () -> Unit,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .testTag("monitoring-sensor-${sensor.id}")
                .clickable(onClick = onClick)
                .padding(start = 26.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = sensor.name.ifBlank { sensor.id },
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = sensor.unit,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
        )
    }
}
