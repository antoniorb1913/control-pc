// Las fracciones de dibujo van inline para poder leer la geometría de los asideros.
@file:Suppress("MagicNumber")

package io.github.antoniorb1913.controlpc.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.antoniorb1913.controlpc.R
import io.github.antoniorb1913.controlpc.monitoring.MONITORING_MAX_CHART_UNITS
import io.github.antoniorb1913.controlpc.monitoring.MonitoringChart
import io.github.antoniorb1913.controlpc.monitoring.MonitoringChartPlacement
import io.github.antoniorb1913.controlpc.monitoring.MonitoringFlowLayout
import io.github.antoniorb1913.controlpc.monitoring.SensorHistorySample
import io.github.antoniorb1913.controlpc.monitoring.layoutMonitoringCharts
import io.github.antoniorb1913.controlpc.protocol.v1.SensorDescriptor
import io.github.antoniorb1913.controlpc.protocol.v1.SensorReading

@Composable
internal fun MonitoringChartBoard(
    charts: List<MonitoringChart>,
    manualLayout: Boolean,
    sensors: Map<String, SensorDescriptor>,
    readings: Map<String, SensorReading>,
    history: Map<String, List<SensorHistorySample>>,
    modifier: Modifier = Modifier,
    editing: Boolean = false,
    onMoveChart: (String, Int) -> Unit = { _, _ -> },
    onResizeChart: (String, Int, Int) -> Unit = { _, _, _ -> },
    onChartParameters: ((MonitoringChart) -> Unit)? = null,
    onChartEditLayout: (() -> Unit)? = null,
    columns: Int? = null,
    cellHeightOverride: Dp? = null,
    presentation: Boolean = false,
) {
    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val metrics = monitoringBoardMetrics(maxWidth, charts, manualLayout, columns, cellHeightOverride)
        val (cellWidth, cellHeight, gap, layout, contentHeight) = metrics
        var draggingChartId by remember { mutableStateOf<String?>(null) }
        var dragOffsetPx by remember { mutableStateOf(Offset.Zero) }
        val targetResolver =
            rememberMonitoringTargetResolver(
                layout = layout,
                cellWidth = cellWidth,
                cellHeight = cellHeight,
                gap = gap,
            )

        Box(modifier = Modifier.fillMaxWidth().height(contentHeight)) {
            layout.placements.forEach { placement ->
                val chart = placement.chart
                val isDragging = draggingChartId == chart.id
                MonitoringPlacedChart(
                    placement = placement,
                    sensor = sensors[chart.sensorId],
                    reading = readings[chart.sensorId],
                    history = history[chart.sensorId].orEmpty(),
                    editing = editing,
                    cellWidth = cellWidth,
                    cellHeight = cellHeight,
                    gap = gap,
                    dragging = isDragging,
                    dragOffsetPx = if (isDragging) dragOffsetPx else Offset.Zero,
                    dragLabel = stringResource(R.string.monitoring_drag_handle),
                    resizeLabel = stringResource(R.string.monitoring_resize_handle),
                    maxWidthUnits = maxOf(metrics.columnCount, chart.widthUnits),
                    maxHeightUnits = MONITORING_MAX_CHART_UNITS,
                    menuActions = monitoringChartMenuActions(chart, editing, onChartParameters, onChartEditLayout),
                    onDragStart = {
                        draggingChartId = chart.id
                        dragOffsetPx = Offset.Zero
                    },
                    onDrag = { offset -> dragOffsetPx = offset },
                    onDragEnd = { offset ->
                        targetResolver.value(chart.id, offset)?.let { targetIndex ->
                            onMoveChart(chart.id, targetIndex)
                        }
                        draggingChartId = null
                        dragOffsetPx = Offset.Zero
                    },
                    onDragCancel = {
                        draggingChartId = null
                        dragOffsetPx = Offset.Zero
                    },
                    onResize = { widthUnits, heightUnits ->
                        onResizeChart(chart.id, widthUnits, heightUnits)
                    },
                    presentation = presentation,
                )
            }
        }
    }
}

private data class MonitoringBoardMetrics(
    val cellWidth: Dp,
    val cellHeight: Dp,
    val gap: Dp,
    val layout: MonitoringFlowLayout,
    val contentHeight: Dp,
    val columnCount: Int,
)

private fun monitoringBoardMetrics(
    maxWidth: Dp,
    charts: List<MonitoringChart>,
    manualLayout: Boolean,
    columnsOverride: Int? = null,
    cellHeightOverride: Dp? = null,
): MonitoringBoardMetrics {
    val columns =
        (columnsOverride ?: if (maxWidth >= TWO_COLUMNS_MIN_WIDTH) 2 else 1)
            .coerceAtLeast(1)
    val cellWidth =
        if (columns == 1) maxWidth else (maxWidth - BOARD_GAP * (columns - 1)) / columns
    val cellHeight = cellHeightOverride ?: BOARD_CELL_HEIGHT
    val layout = layoutMonitoringCharts(charts = charts, manualLayout = manualLayout, columns = columns)
    val contentHeight =
        if (layout.totalRows == 0) {
            0.dp
        } else {
            cellHeight * layout.totalRows + BOARD_GAP * (layout.totalRows - 1)
        }
    return MonitoringBoardMetrics(
        cellWidth = cellWidth,
        cellHeight = cellHeight,
        gap = BOARD_GAP,
        layout = layout,
        contentHeight = contentHeight,
        columnCount = columns,
    )
}

@Composable
private fun rememberMonitoringTargetResolver(
    layout: MonitoringFlowLayout,
    cellWidth: Dp,
    cellHeight: Dp,
    gap: Dp,
): State<(String, Offset) -> Int?> {
    val density = LocalDensity.current
    val cellWidthPx = with(density) { cellWidth.toPx() }
    val cellHeightPx = with(density) { cellHeight.toPx() }
    val gapPx = with(density) { gap.toPx() }
    return rememberUpdatedState(
        newValue = { chartId, offset ->
            monitoringTargetIndex(
                placements = layout.placements,
                chartId = chartId,
                dragOffsetPx = offset,
                cellWidthPx = cellWidthPx,
                cellHeightPx = cellHeightPx,
                gapPx = gapPx,
            )
        },
    )
}

private fun monitoringTargetIndex(
    placements: List<MonitoringChartPlacement>,
    chartId: String,
    dragOffsetPx: Offset,
    cellWidthPx: Float,
    cellHeightPx: Float,
    gapPx: Float,
): Int? {
    val draggedIndex = placements.indexOfFirst { it.chart.id == chartId }
    if (draggedIndex < 0) {
        return null
    }

    val centers =
        placements.map { placement ->
            placementCenterPx(
                placement = placement,
                cellWidthPx = cellWidthPx,
                cellHeightPx = cellHeightPx,
                gapPx = gapPx,
            )
        }
    val targetCenter = centers[draggedIndex] + dragOffsetPx
    return centers.indices.minByOrNull { index ->
        squaredDistance(centers[index], targetCenter)
    }
}

private fun placementCenterPx(
    placement: MonitoringChartPlacement,
    cellWidthPx: Float,
    cellHeightPx: Float,
    gapPx: Float,
): Offset {
    val width = placement.widthUnits * cellWidthPx + (placement.widthUnits - 1) * gapPx
    val height = placement.heightUnits * cellHeightPx + (placement.heightUnits - 1) * gapPx
    return Offset(
        x = placement.xUnits * (cellWidthPx + gapPx) + width / 2f,
        y = placement.yUnits * (cellHeightPx + gapPx) + height / 2f,
    )
}

private fun squaredDistance(
    first: Offset,
    second: Offset,
): Float {
    val dx = first.x - second.x
    val dy = first.y - second.y
    return dx * dx + dy * dy
}

private val TWO_COLUMNS_MIN_WIDTH = 420.dp
internal val BOARD_GAP = 12.dp
internal val BOARD_CELL_HEIGHT = 158.dp
