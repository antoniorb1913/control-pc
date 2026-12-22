// Las fracciones de dibujo van inline para poder leer la geometría de los asideros.
@file:Suppress("MagicNumber")

package io.github.antoniorb1913.controlpc.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import io.github.antoniorb1913.controlpc.R
import io.github.antoniorb1913.controlpc.monitoring.MonitoringChart
import io.github.antoniorb1913.controlpc.monitoring.MonitoringChartPlacement
import io.github.antoniorb1913.controlpc.monitoring.SensorHistorySample
import io.github.antoniorb1913.controlpc.protocol.v1.SensorDescriptor
import io.github.antoniorb1913.controlpc.protocol.v1.SensorReading
import io.github.antoniorb1913.controlpc.ui.theme.ControlPcColors
import kotlin.math.roundToInt

internal fun monitoringChartMenuActions(
    chart: MonitoringChart,
    editing: Boolean,
    onChartParameters: ((MonitoringChart) -> Unit)?,
    onChartEditLayout: (() -> Unit)?,
): MonitoringChartMenuActions? =
    if (!editing && onChartParameters != null && onChartEditLayout != null) {
        MonitoringChartMenuActions(
            onParameters = { onChartParameters(chart) },
            onEdit = onChartEditLayout,
        )
    } else {
        null
    }

@Composable
internal fun MonitoringPlacedChart(
    placement: MonitoringChartPlacement,
    sensor: SensorDescriptor?,
    reading: SensorReading?,
    history: List<SensorHistorySample>,
    editing: Boolean,
    cellWidth: Dp,
    cellHeight: Dp,
    gap: Dp,
    dragging: Boolean,
    dragOffsetPx: Offset,
    dragLabel: String,
    resizeLabel: String,
    maxWidthUnits: Int,
    maxHeightUnits: Int,
    menuActions: MonitoringChartMenuActions?,
    onDragStart: () -> Unit,
    onDrag: (Offset) -> Unit,
    onDragEnd: (Offset) -> Unit,
    onDragCancel: () -> Unit,
    onResize: (Int, Int) -> Unit,
    presentation: Boolean = false,
) {
    val chart = placement.chart
    val left = (cellWidth + gap) * placement.xUnits
    val top = (cellHeight + gap) * placement.yUnits
    val width = cellWidth * placement.widthUnits + gap * (placement.widthUnits - 1)
    val height = cellHeight * placement.heightUnits + gap * (placement.heightUnits - 1)
    var showMenu by remember { mutableStateOf(false) }

    Box(
        modifier =
            Modifier
                .offset(x = left, y = top)
                .size(width = width, height = height)
                .zIndex(if (dragging) 1f else 0f)
                .graphicsLayer {
                    translationX = dragOffsetPx.x
                    translationY = dragOffsetPx.y
                    scaleX = if (dragging) DRAG_SCALE else 1f
                    scaleY = if (dragging) DRAG_SCALE else 1f
                }.then(
                    if (menuActions != null) {
                        Modifier.pointerInput(chart.id) {
                            detectTapGestures(onLongPress = { showMenu = true })
                        }
                    } else {
                        Modifier
                    },
                ),
    ) {
        MonitoringChartCard(
            chart = chart,
            sensor = sensor,
            reading = reading,
            history = history,
            editing = editing,
            presentation = presentation,
            modifier = Modifier.fillMaxWidth().height(height),
        )
        MonitoringPlacedChartHandles(
            chart = chart,
            editing = editing,
            dragLabel = dragLabel,
            resizeLabel = resizeLabel,
            maxWidthUnits = maxWidthUnits,
            maxHeightUnits = maxHeightUnits,
            onDragStart = onDragStart,
            onDrag = onDrag,
            onDragEnd = onDragEnd,
            onDragCancel = onDragCancel,
            onResize = onResize,
        )
        if (menuActions != null && showMenu) {
            MonitoringChartMenu(
                actions = menuActions,
                onDismiss = { showMenu = false },
            )
        }
    }
}

@Composable
private fun BoxScope.MonitoringPlacedChartHandles(
    chart: MonitoringChart,
    editing: Boolean,
    dragLabel: String,
    resizeLabel: String,
    maxWidthUnits: Int,
    maxHeightUnits: Int,
    onDragStart: () -> Unit,
    onDrag: (Offset) -> Unit,
    onDragEnd: (Offset) -> Unit,
    onDragCancel: () -> Unit,
    onResize: (Int, Int) -> Unit,
) {
    if (!editing) {
        return
    }
    MonitoringChartDragSurface(
        chartId = chart.id,
        onDragStart = onDragStart,
        onDrag = onDrag,
        onDragEnd = onDragEnd,
        onDragCancel = onDragCancel,
        modifier = Modifier.matchParentSize(),
    )
    MonitoringDragHandle(
        chartId = chart.id,
        label = dragLabel,
        onDragStart = onDragStart,
        onDrag = onDrag,
        onDragEnd = onDragEnd,
        onDragCancel = onDragCancel,
        modifier = Modifier.align(Alignment.TopStart).padding(4.dp),
    )
    MonitoringResizeHandle(
        chartId = chart.id,
        widthUnits = chart.widthUnits,
        heightUnits = chart.heightUnits,
        maxWidthUnits = maxWidthUnits,
        maxHeightUnits = maxHeightUnits,
        label = resizeLabel,
        onResize = onResize,
        modifier = Modifier.align(Alignment.BottomEnd).padding(4.dp),
    )
}

@Composable
internal fun MonitoringChartMenu(
    actions: MonitoringChartMenuActions,
    onDismiss: () -> Unit,
) {
    DropdownMenu(expanded = true, onDismissRequest = onDismiss) {
        DropdownMenuItem(
            text = { Text(stringResource(R.string.monitoring_chart_parameters)) },
            onClick = {
                onDismiss()
                actions.onParameters()
            },
        )
        DropdownMenuItem(
            text = { Text(stringResource(R.string.monitoring_chart_edit)) },
            onClick = {
                onDismiss()
                actions.onEdit()
            },
        )
        actions.onDelete?.let { onDelete ->
            DropdownMenuItem(
                text = {
                    Text(
                        text = stringResource(R.string.monitoring_chart_delete),
                        color = ControlPcColors.Error,
                    )
                },
                onClick = {
                    onDismiss()
                    onDelete()
                },
            )
        }
    }
}

internal data class MonitoringChartMenuActions(
    val onParameters: () -> Unit,
    val onEdit: () -> Unit,
    val onDelete: (() -> Unit)? = null,
)

@Composable
internal fun MonitoringDragHandle(
    chartId: String,
    label: String,
    onDragStart: () -> Unit,
    onDrag: (Offset) -> Unit,
    onDragEnd: (Offset) -> Unit,
    onDragCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val latestOnDragStart by rememberUpdatedState(onDragStart)
    val latestOnDrag by rememberUpdatedState(onDrag)
    val latestOnDragEnd by rememberUpdatedState(onDragEnd)
    val latestOnDragCancel by rememberUpdatedState(onDragCancel)
    val shape = CircleShape

    Box(
        modifier =
            modifier
                .size(HANDLE_SIZE)
                .systemGestureExclusion()
                .clip(shape)
                .background(HANDLE_BACKGROUND)
                .border(HANDLE_BORDER_WIDTH, HANDLE_BORDER, shape)
                .semantics { contentDescription = label }
                .monitoringDragInput(
                    chartId = chartId,
                    onDragStart = { latestOnDragStart() },
                    onDrag = { total -> latestOnDrag(total) },
                    onDragEnd = { total -> latestOnDragEnd(total) },
                    onDragCancel = { latestOnDragCancel() },
                ),
        contentAlignment = Alignment.Center,
    ) {
        DragGripGlyph(modifier = Modifier.size(HANDLE_GLYPH_SIZE))
    }
}

@Composable
internal fun MonitoringChartDragSurface(
    chartId: String,
    onDragStart: () -> Unit,
    onDrag: (Offset) -> Unit,
    onDragEnd: (Offset) -> Unit,
    onDragCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val latestOnDragStart by rememberUpdatedState(onDragStart)
    val latestOnDrag by rememberUpdatedState(onDrag)
    val latestOnDragEnd by rememberUpdatedState(onDragEnd)
    val latestOnDragCancel by rememberUpdatedState(onDragCancel)

    Box(
        modifier =
            modifier.monitoringDragInput(
                chartId = chartId,
                onDragStart = { latestOnDragStart() },
                onDrag = { total -> latestOnDrag(total) },
                onDragEnd = { total -> latestOnDragEnd(total) },
                onDragCancel = { latestOnDragCancel() },
            ),
    )
}

private fun Modifier.monitoringDragInput(
    chartId: String,
    onDragStart: () -> Unit,
    onDrag: (Offset) -> Unit,
    onDragEnd: (Offset) -> Unit,
    onDragCancel: () -> Unit,
): Modifier =
    pointerInput(chartId) {
        var total = Offset.Zero
        detectDragGestures(
            onDragStart = {
                total = Offset.Zero
                onDragStart()
            },
            onDrag = { change, dragAmount ->
                change.consume()
                total += dragAmount
                onDrag(total)
            },
            onDragEnd = { onDragEnd(total) },
            onDragCancel = onDragCancel,
        )
    }

@Composable
private fun MonitoringResizeHandle(
    chartId: String,
    widthUnits: Int,
    heightUnits: Int,
    maxWidthUnits: Int,
    maxHeightUnits: Int,
    label: String,
    onResize: (Int, Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val latestOnResize by rememberUpdatedState(onResize)
    val shape = RoundedCornerShape(HANDLE_CORNER_RADIUS)

    Box(
        modifier =
            modifier
                .size(HANDLE_SIZE)
                .systemGestureExclusion()
                .clip(shape)
                .background(HANDLE_BACKGROUND)
                .border(HANDLE_BORDER_WIDTH, HANDLE_BORDER, shape)
                .semantics { contentDescription = label }
                .pointerInput(chartId, widthUnits, heightUnits, maxWidthUnits, maxHeightUnits) {
                    val threshold = RESIZE_DRAG_THRESHOLD.toPx()
                    var total = Offset.Zero
                    detectDragGestures(
                        onDragStart = { total = Offset.Zero },
                        onDrag = { change, dragAmount ->
                            change.consume()
                            total += dragAmount
                        },
                        onDragEnd = {
                            val width =
                                (widthUnits + (total.x / threshold).roundToInt())
                                    .coerceIn(1, maxWidthUnits)
                            val height =
                                (heightUnits + (total.y / threshold).roundToInt())
                                    .coerceIn(1, maxHeightUnits)
                            if (width != widthUnits || height != heightUnits) {
                                latestOnResize(width, height)
                            }
                        },
                    )
                },
        contentAlignment = Alignment.Center,
    ) {
        ResizeGripGlyph(modifier = Modifier.size(HANDLE_GLYPH_SIZE))
    }
}

@Composable
private fun DragGripGlyph(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val stroke = size.height * GRIP_STROKE_FRACTION
        GRIP_ROWS.forEach { fraction ->
            drawLine(
                color = HANDLE_GLYPH_COLOR,
                start = Offset(0f, size.height * fraction),
                end = Offset(size.width, size.height * fraction),
                strokeWidth = stroke,
                cap = StrokeCap.Round,
            )
        }
    }
}

@Composable
private fun ResizeGripGlyph(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val stroke = size.minDimension * GRIP_STROKE_FRACTION
        RESIZE_GRIP_LINES.forEach { (startFraction, endFraction) ->
            drawLine(
                color = HANDLE_GLYPH_COLOR,
                start = Offset(size.width * startFraction, size.height),
                end = Offset(size.width, size.height * endFraction),
                strokeWidth = stroke,
                cap = StrokeCap.Round,
            )
        }
    }
}

private val HANDLE_SIZE = 24.dp
private val HANDLE_GLYPH_SIZE = 12.dp
private val HANDLE_CORNER_RADIUS = 6.dp
private val HANDLE_BORDER_WIDTH = 1.dp
private val RESIZE_DRAG_THRESHOLD = 28.dp
private val HANDLE_BACKGROUND = Color.Black.copy(alpha = 0.72f)
private val HANDLE_BORDER = ControlPcColors.TextSecondary.copy(alpha = 0.35f)
private val HANDLE_GLYPH_COLOR = ControlPcColors.TextPrimary.copy(alpha = 0.85f)
private val GRIP_ROWS = listOf(0.25f, 0.50f, 0.75f)
private val RESIZE_GRIP_LINES = listOf(0.35f to 0.95f, 0.68f to 0.70f, 0.95f to 0.35f)
private const val GRIP_STROKE_FRACTION = 0.12f
private const val DRAG_SCALE = 1.02f
