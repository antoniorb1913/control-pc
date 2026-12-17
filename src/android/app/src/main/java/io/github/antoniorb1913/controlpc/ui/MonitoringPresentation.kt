package io.github.antoniorb1913.controlpc.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.antoniorb1913.controlpc.R
import io.github.antoniorb1913.controlpc.monitoring.MonitoringAction
import io.github.antoniorb1913.controlpc.monitoring.MonitoringChart
import io.github.antoniorb1913.controlpc.monitoring.MonitoringChartBounds
import io.github.antoniorb1913.controlpc.monitoring.MonitoringProfile
import io.github.antoniorb1913.controlpc.monitoring.SensorHistorySample
import io.github.antoniorb1913.controlpc.monitoring.layoutMonitoringCharts
import io.github.antoniorb1913.controlpc.monitoring.monitoringVolumeDefaultRange
import io.github.antoniorb1913.controlpc.protocol.v1.SensorDescriptor
import io.github.antoniorb1913.controlpc.protocol.v1.SensorReading
import io.github.antoniorb1913.controlpc.ui.theme.ControlPcColors

@Composable
internal fun MonitoringPresentationScreen(
    profile: MonitoringProfile,
    sensors: Map<String, SensorDescriptor>,
    readings: Map<String, SensorReading>,
    history: Map<String, List<SensorHistorySample>>,
    onAction: (MonitoringAction) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var editingLayout by rememberSaveable { mutableStateOf(false) }
    var chartToConfigureId by rememberSaveable { mutableStateOf<String?>(null) }
    var chartChangingSensorId by rememberSaveable { mutableStateOf<String?>(null) }

    BackHandler {
        if (editingLayout) editingLayout = false else onBack()
    }
    LaunchedEffect(profile.charts.isEmpty()) {
        if (profile.charts.isEmpty()) {
            onBack()
        }
    }

    Box(
        modifier =
            modifier
                .fillMaxSize()
                .background(Color.Black)
                .testTag("monitoring-presentation"),
    ) {
        MonitoringPresentationContent(
            profile = profile,
            sensors = sensors,
            readings = readings,
            history = history,
            editingLayout = editingLayout,
            onAction = onAction,
            onChartParameters = { chart -> chartToConfigureId = chart.id },
            onChartDelete = { chart -> onAction(MonitoringAction.RemoveChart(chart.id)) },
            onChartEditLayout = { editingLayout = true },
        )
        if (editingLayout) {
            MonitoringLayoutDoneButton(
                onClick = { editingLayout = false },
                modifier =
                    Modifier
                        .align(Alignment.TopEnd)
                        .safeDrawingPadding()
                        .padding(PRESENTATION_DONE_PADDING),
            )
        }
    }

    MonitoringPresentationDialogs(
        profile = profile,
        sensors = sensors,
        readings = readings,
        history = history,
        chartToConfigureId = chartToConfigureId,
        chartChangingSensorId = chartChangingSensorId,
        onAction = onAction,
        onConfigureDismiss = { chartToConfigureId = null },
        onSensorChangeDismiss = { chartChangingSensorId = null },
        onChartSensorRequest = { updatedChart ->
            onAction(MonitoringAction.UpdateChart(updatedChart))
            chartToConfigureId = null
            chartChangingSensorId = updatedChart.id
        },
    )
}

@Composable
private fun MonitoringPresentationDialogs(
    profile: MonitoringProfile,
    sensors: Map<String, SensorDescriptor>,
    readings: Map<String, SensorReading>,
    history: Map<String, List<SensorHistorySample>>,
    chartToConfigureId: String?,
    chartChangingSensorId: String?,
    onAction: (MonitoringAction) -> Unit,
    onConfigureDismiss: () -> Unit,
    onSensorChangeDismiss: () -> Unit,
    onChartSensorRequest: (MonitoringChart) -> Unit,
) {
    chartToConfigureId?.let { chartId ->
        profile.charts.firstOrNull { it.id == chartId }?.let { chart ->
            MonitoringChartConfigHost(
                chart = chart,
                sensors = sensors,
                readings = readings,
                history = history,
                onAction = onAction,
                onDismiss = onConfigureDismiss,
                onChangeSensor = onChartSensorRequest,
            )
        }
    }
    chartChangingSensorId?.let { chartId ->
        profile.charts.firstOrNull { it.id == chartId }?.let { chart ->
            MonitoringSensorPickerDialog(
                title = stringResource(R.string.monitoring_change_sensor),
                sensors = sensors.values.toList(),
                onSelect = { sensorId ->
                    val range = monitoringVolumeDefaultRange(sensorId, readings)
                    onAction(
                        MonitoringAction.UpdateChart(
                            chart.copy(
                                sensorId = sensorId,
                                rangeMin = range?.min,
                                rangeMax = range?.max,
                            ),
                        ),
                    )
                    onSensorChangeDismiss()
                },
                onDismiss = onSensorChangeDismiss,
            )
        }
    }
}

@Composable
private fun MonitoringPresentationContent(
    profile: MonitoringProfile,
    sensors: Map<String, SensorDescriptor>,
    readings: Map<String, SensorReading>,
    history: Map<String, List<SensorHistorySample>>,
    editingLayout: Boolean,
    onAction: (MonitoringAction) -> Unit,
    onChartParameters: (MonitoringChart) -> Unit,
    onChartDelete: (MonitoringChart) -> Unit,
    onChartEditLayout: () -> Unit,
) {
    BoxWithConstraints(
        modifier =
            Modifier
                .fillMaxSize(),
    ) {
        if (profile.freeLayout) {
            MonitoringFreeChartBoard(
                charts = profile.charts,
                sensors = sensors,
                readings = readings,
                history = history,
                editing = editingLayout,
                presentation = true,
                onChartParameters = onChartParameters,
                onChartDelete = onChartDelete,
                onEditLayout = onChartEditLayout,
                onBoundsChanged = { chartId, bounds ->
                    onAction(MonitoringAction.UpdateChartBounds(chartId, bounds))
                },
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            MonitoringGridLayoutContent(
                profile = profile,
                sensors = sensors,
                readings = readings,
                history = history,
                maxWidth = maxWidth,
                maxHeight = maxHeight,
                onAction = onAction,
            )
        }
    }
}

@Composable
private fun MonitoringGridLayoutContent(
    profile: MonitoringProfile,
    sensors: Map<String, SensorDescriptor>,
    readings: Map<String, SensorReading>,
    history: Map<String, List<SensorHistorySample>>,
    maxWidth: Dp,
    maxHeight: Dp,
    onAction: (MonitoringAction) -> Unit,
) {
    val metrics =
        presentationChartMetrics(
            charts = profile.charts,
            manualLayout = profile.manualLayout,
            maxWidth = maxWidth,
            maxHeight = maxHeight,
        )
    val freeBounds =
        if (profile.charts.isEmpty()) {
            emptyMap()
        } else {
            monitoringFreeBoundsFromGrid(
                charts = profile.charts,
                manualLayout = profile.manualLayout,
                metrics = metrics,
                maxWidth = maxWidth,
                maxHeight = maxHeight,
            )
        }
    LaunchedEffect(profile.id, profile.freeLayout) {
        if (profile.charts.isNotEmpty()) {
            onAction(MonitoringAction.ConvertToFreeLayout(freeBounds))
        }
    }
    Column(
        modifier =
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
    ) {
        MonitoringChartBoard(
            charts = profile.charts,
            manualLayout = profile.manualLayout,
            sensors = sensors,
            readings = readings,
            history = history,
            columns = metrics.columns,
            cellHeightOverride = metrics.cellHeight,
            presentation = true,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun MonitoringChartConfigHost(
    chart: MonitoringChart,
    sensors: Map<String, SensorDescriptor>,
    readings: Map<String, SensorReading>,
    history: Map<String, List<SensorHistorySample>>,
    onAction: (MonitoringAction) -> Unit,
    onDismiss: () -> Unit,
    onChangeSensor: (MonitoringChart) -> Unit,
) {
    MonitoringChartConfigDialog(
        chart = chart,
        sensor = sensors[chart.sensorId],
        currentValue = readings[chart.sensorId].monitoringCurrentValue(),
        history = history[chart.sensorId].orEmpty(),
        onSave = { updated ->
            onAction(MonitoringAction.UpdateChart(updated))
            onDismiss()
        },
        onChangeSensor = onChangeSensor,
        onDismiss = onDismiss,
    )
}

@Composable
private fun MonitoringLayoutDoneButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Text(
        text = stringResource(R.string.monitoring_done),
        modifier =
            modifier
                .clip(RoundedCornerShape(LAYOUT_DONE_CORNER_RADIUS))
                .background(Color.Black.copy(alpha = LAYOUT_DONE_BACKGROUND_ALPHA))
                .clickable(onClick = onClick)
                .padding(horizontal = LAYOUT_DONE_HORIZONTAL_PADDING, vertical = LAYOUT_DONE_VERTICAL_PADDING)
                .testTag("monitoring-layout-done"),
        style = MaterialTheme.typography.labelMedium,
        color = ControlPcColors.TextPrimary,
    )
}

internal data class MonitoringPresentationMetrics(
    val columns: Int,
    val cellHeight: Dp,
)

internal fun presentationChartMetrics(
    charts: List<MonitoringChart>,
    manualLayout: Boolean,
    maxWidth: Dp,
    maxHeight: Dp,
): MonitoringPresentationMetrics {
    val chartCount = charts.size.coerceAtLeast(1)
    val maxColumnsByWidth =
        ((maxWidth + BOARD_GAP) / (PRESENTATION_MIN_CELL_WIDTH + BOARD_GAP))
            .toInt()
            .coerceAtLeast(1)
    val maxColumns = minOf(PRESENTATION_MAX_COLUMNS, maxColumnsByWidth, chartCount)
    val targetColumns = if (chartCount <= 2) chartCount else (chartCount + 1) / 2
    val columns = targetColumns.coerceIn(1, maxColumns)
    val layout = layoutMonitoringCharts(charts, manualLayout, columns)
    val rows = layout.totalRows.coerceAtLeast(1)
    val fillHeight = (maxHeight - BOARD_GAP * (rows - 1)) / rows
    val cellHeight = fillHeight.coerceAtLeast(BOARD_CELL_HEIGHT)
    return MonitoringPresentationMetrics(columns = columns, cellHeight = cellHeight)
}

internal fun monitoringFreeBoundsFromGrid(
    charts: List<MonitoringChart>,
    manualLayout: Boolean,
    metrics: MonitoringPresentationMetrics,
    maxWidth: Dp,
    maxHeight: Dp,
): Map<String, MonitoringChartBounds> {
    if (charts.isEmpty() || maxWidth.value <= 0f || maxHeight.value <= 0f) {
        return emptyMap()
    }
    val columns = metrics.columns.coerceAtLeast(1)
    val cellWidth =
        if (columns == 1) maxWidth else (maxWidth - BOARD_GAP * (columns - 1)) / columns
    val layout = layoutMonitoringCharts(charts, manualLayout, columns)
    val rows = layout.totalRows.coerceAtLeast(1)
    val contentHeight = metrics.cellHeight * rows + BOARD_GAP * (rows - 1)
    val verticalExtent = maxOf(maxHeight, contentHeight).value
    val boundsByChartId = linkedMapOf<String, MonitoringChartBounds>()
    layout.placements.forEach { placement ->
        val chart = placement.chart
        val left = (cellWidth + BOARD_GAP) * placement.xUnits
        val top = (metrics.cellHeight + BOARD_GAP) * placement.yUnits
        val width = cellWidth * placement.widthUnits + BOARD_GAP * (placement.widthUnits - 1)
        val height =
            metrics.cellHeight * placement.heightUnits + BOARD_GAP * (placement.heightUnits - 1)
        val leftFraction = (left.value / maxWidth.value).coerceIn(0f, 1f)
        val topFraction = (top.value / verticalExtent).coerceIn(0f, 1f)
        boundsByChartId[chart.id] =
            MonitoringChartBounds(
                left = leftFraction,
                top = topFraction,
                width = (width.value / maxWidth.value).coerceIn(MIN_FREE_CHART_FRACTION, 1f - leftFraction),
                height = (height.value / verticalExtent).coerceIn(MIN_FREE_CHART_FRACTION, 1f - topFraction),
            )
    }
    return boundsByChartId
}

private val PRESENTATION_MIN_CELL_WIDTH = 150.dp
private const val PRESENTATION_MAX_COLUMNS = 4
private val PRESENTATION_DONE_PADDING = 8.dp
private val LAYOUT_DONE_HORIZONTAL_PADDING = 10.dp
private val LAYOUT_DONE_VERTICAL_PADDING = 5.dp
private val LAYOUT_DONE_CORNER_RADIUS = 14.dp
private const val LAYOUT_DONE_BACKGROUND_ALPHA = 0.72f
private const val MIN_FREE_CHART_FRACTION = 0.001f
