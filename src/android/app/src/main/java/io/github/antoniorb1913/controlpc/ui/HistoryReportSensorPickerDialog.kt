@file:Suppress("MagicNumber")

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
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import io.github.antoniorb1913.controlpc.R
import io.github.antoniorb1913.controlpc.history.HISTORY_REPORT_MAX_SENSORS
import io.github.antoniorb1913.controlpc.monitoring.SensorTreeGroup
import io.github.antoniorb1913.controlpc.monitoring.buildSensorTree
import io.github.antoniorb1913.controlpc.protocol.v1.SensorDescriptor
import io.github.antoniorb1913.controlpc.ui.theme.ControlPcColors
import java.util.Locale

@Composable
internal fun HistoryReportSensorPickerDialog(
    sensors: List<SensorDescriptor>,
    selectedIds: Set<String>,
    onToggleSensor: (String) -> Unit,
    onDone: () -> Unit,
) {
    var query by remember { mutableStateOf("") }
    var expandedGroupIds by remember { mutableStateOf(emptySet<String>()) }
    val tree = remember(sensors) { buildSensorTree(sensors) }
    val normalizedQuery = query.trim().lowercase(Locale.ROOT)
    val visibleGroups =
        remember(tree, normalizedQuery) {
            visibleHistoryReportGroups(tree, normalizedQuery)
        }

    Dialog(
        onDismissRequest = onDone,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(modifier = Modifier.fillMaxSize().testTag("report-sensor-picker")) {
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
                HistoryReportSensorPickerHeader(
                    selectedCount = selectedIds.size,
                    query = query,
                    onQueryChange = { query = it },
                    onDone = onDone,
                )
                HistoryReportSensorPickerBody(
                    sensorsEmpty = sensors.isEmpty(),
                    visibleGroups = visibleGroups,
                    selectedIds = selectedIds,
                    query = normalizedQuery,
                    expandedGroupIds = expandedGroupIds,
                    onToggleExpanded = { groupId ->
                        expandedGroupIds =
                            if (groupId in expandedGroupIds) {
                                expandedGroupIds - groupId
                            } else {
                                expandedGroupIds + groupId
                            }
                    },
                    onToggleSensor = onToggleSensor,
                    modifier = Modifier.fillMaxWidth().weight(1f).padding(top = 10.dp),
                )
            }
        }
    }
}

private fun visibleHistoryReportGroups(
    tree: List<SensorTreeGroup>,
    normalizedQuery: String,
): List<Pair<SensorTreeGroup, List<SensorDescriptor>>> =
    tree.mapNotNull { group ->
        val groupMatches = group.title.lowercase(Locale.ROOT).contains(normalizedQuery)
        val matchingSensors =
            if (normalizedQuery.isEmpty() || groupMatches) {
                group.sensors
            } else {
                group.sensors.filter { sensor ->
                    sensor.name.lowercase(Locale.ROOT).contains(normalizedQuery)
                }
            }
        matchingSensors.takeIf { it.isNotEmpty() }?.let { group to it }
    }

@Composable
private fun HistoryReportSensorPickerHeader(
    selectedCount: Int,
    query: String,
    onQueryChange: (String) -> Unit,
    onDone: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.report_sensor_picker_title),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
                text =
                    pluralStringResource(
                        R.plurals.report_sensor_picker_count,
                        selectedCount,
                        selectedCount,
                    ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        InteriorTextButton(
            text = stringResource(R.string.report_sensor_picker_done),
            onClick = onDone,
            accent = ControlPcColors.MonitorAccent,
            compact = true,
            modifier = Modifier.testTag("report-sensor-done"),
        )
    }
    if (selectedCount >= HISTORY_REPORT_MAX_SENSORS) {
        Text(
            text =
                pluralStringResource(
                    R.plurals.report_sensor_picker_limit,
                    HISTORY_REPORT_MAX_SENSORS,
                    HISTORY_REPORT_MAX_SENSORS,
                ),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error,
        )
    }
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        modifier = Modifier.fillMaxWidth().testTag("report-sensor-search"),
        label = { Text(stringResource(R.string.monitoring_sensor_search)) },
        singleLine = true,
        shape = RoundedCornerShape(14.dp),
        colors = interiorTextFieldColors(ControlPcColors.MonitorAccent),
    )
}

@Composable
private fun HistoryReportSensorPickerBody(
    sensorsEmpty: Boolean,
    visibleGroups: List<Pair<SensorTreeGroup, List<SensorDescriptor>>>,
    selectedIds: Set<String>,
    query: String,
    expandedGroupIds: Set<String>,
    onToggleExpanded: (String) -> Unit,
    onToggleSensor: (String) -> Unit,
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
                    item(key = "report-group-${group.id}") {
                        HistoryReportSensorGroupRow(
                            title =
                                stringResource(
                                    R.string.monitoring_sensor_group_count,
                                    group.title,
                                    matchingSensors.size,
                                ),
                            expanded = expanded,
                            testTag = "report-sensor-group-${group.id}",
                            onClick = { onToggleExpanded(group.id) },
                        )
                    }
                    if (expanded) {
                        items(
                            items = matchingSensors,
                            key = { sensor -> "report-sensor-${sensor.id}" },
                        ) { sensor ->
                            val selected = sensor.id in selectedIds
                            val canToggle = selected || selectedIds.size < HISTORY_REPORT_MAX_SENSORS
                            HistoryReportSensorOptionRow(
                                sensor = sensor,
                                selected = selected,
                                enabled = canToggle,
                                onClick = { onToggleSensor(sensor.id) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HistoryReportSensorGroupRow(
    title: String,
    expanded: Boolean,
    testTag: String,
    onClick: () -> Unit,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .testTag(testTag)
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
private fun HistoryReportSensorOptionRow(
    sensor: SensorDescriptor,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .testTag("report-sensor-${sensor.id}")
                .clickable(enabled = enabled, onClick = onClick)
                .padding(start = 12.dp, top = 6.dp, bottom = 6.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(
            checked = selected,
            onCheckedChange = { onClick() },
            enabled = enabled,
            colors =
                CheckboxDefaults.colors(
                    checkedColor = ControlPcColors.MonitorAccent,
                    checkmarkColor = Color(0xFF03131F),
                    uncheckedColor = ControlPcColors.TextSecondary,
                ),
        )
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
