// Las fracciones del lienzo y los tamaños en dp se agrupan en constantes al final del archivo.
@file:Suppress("MagicNumber", "LongParameterList")

package io.github.antoniorb1913.controlpc.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.systemGestureExclusion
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import io.github.antoniorb1913.controlpc.R
import io.github.antoniorb1913.controlpc.monitoring.MonitoringChart
import io.github.antoniorb1913.controlpc.monitoring.MonitoringChartBounds
import io.github.antoniorb1913.controlpc.monitoring.SensorHistorySample
import io.github.antoniorb1913.controlpc.protocol.v1.SensorDescriptor
import io.github.antoniorb1913.controlpc.protocol.v1.SensorReading
import io.github.antoniorb1913.controlpc.ui.theme.ControlPcColors
import kotlin.math.roundToInt

@Composable
internal fun MonitoringFreeChartBoard(
    charts: List<MonitoringChart>,
    sensors: Map<String, SensorDescriptor>,
    readings: Map<String, SensorReading>,
    history: Map<String, List<SensorHistorySample>>,
    editing: Boolean,
    presentation: Boolean,
    modifier: Modifier = Modifier,
    onChartParameters: ((MonitoringChart) -> Unit)? = null,
    onChartDelete: ((MonitoringChart) -> Unit)? = null,
    onEditLayout: (() -> Unit)? = null,
    onBoundsChanged: (String, MonitoringChartBounds) -> Unit = { _, _ -> },
) {
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val canvasWidth = maxWidth
        val canvasHeight = maxHeight
        charts.forEach { chart ->
            val bounds = chart.bounds ?: return@forEach
            MonitoringFreePlacedChart(
                chart = chart,
                bounds = bounds,
                sensor = sensors[chart.sensorId],
                reading = readings[chart.sensorId],
                history = history[chart.sensorId].orEmpty(),
                editing = editing,
                presentation = presentation,
                canvasWidth = canvasWidth,
                canvasHeight = canvasHeight,
                onChartParameters = onChartParameters,
                onChartDelete = onChartDelete,
                onEditLayout = onEditLayout,
                onBoundsChanged = onBoundsChanged,
            )
        }
    }
}

@Composable
private fun MonitoringFreePlacedChart(
    chart: MonitoringChart,
    bounds: MonitoringChartBounds,
    sensor: SensorDescriptor?,
    reading: SensorReading?,
    history: List<SensorHistorySample>,
    editing: Boolean,
    presentation: Boolean,
    canvasWidth: Dp,
    canvasHeight: Dp,
    onChartParameters: ((MonitoringChart) -> Unit)?,
    onChartDelete: ((MonitoringChart) -> Unit)?,
    onEditLayout: (() -> Unit)?,
    onBoundsChanged: (String, MonitoringChartBounds) -> Unit,
) {
    val density = LocalDensity.current
    val canvasWidthPx = with(density) { canvasWidth.toPx() }
    val canvasHeightPx = with(density) { canvasHeight.toPx() }
    val minWidth = (with(density) { FREE_MIN_CARD_WIDTH.toPx() } / canvasWidthPx).coerceAtMost(1f)
    val minHeight = (with(density) { FREE_MIN_CARD_HEIGHT.toPx() } / canvasHeightPx).coerceAtMost(1f)
    val editor =
        remember(chart.id) {
            MonitoringFreeBoundsEditor(
                initialBounds = bounds,
                canvasWidthPx = canvasWidthPx,
                canvasHeightPx = canvasHeightPx,
                minWidth = minWidth,
                minHeight = minHeight,
            )
        }
    Box(
        modifier =
            Modifier
                .offset(
                    x = canvasWidth * editor.currentBounds.left,
                    y = canvasHeight * editor.currentBounds.top,
                ).size(
                    width = canvasWidth * editor.currentBounds.width,
                    height = canvasHeight * editor.currentBounds.height,
                ).zIndex(if (editor.gestureActive) 1f else 0f),
    ) {
        MonitoringChartCard(
            chart = chart,
            sensor = sensor,
            reading = reading,
            history = history,
            editing = editing,
            presentation = presentation,
            modifier = Modifier.fillMaxSize(),
        )
        if (editing) {
            MonitoringFreeEditingControls(
                chartId = chart.id,
                editor = editor,
                dragLabel = stringResource(R.string.monitoring_drag_handle),
                resizeLabel = stringResource(R.string.monitoring_resize_handle),
                onBoundsChanged = onBoundsChanged,
            )
        }
        if (!editing) {
            MonitoringFreeChartMenuOverlay(
                chart = chart,
                onChartParameters = onChartParameters,
                onChartDelete = onChartDelete,
                onEditLayout = onEditLayout,
            )
        }
    }
}

@Composable
private fun MonitoringFreeChartMenuOverlay(
    chart: MonitoringChart,
    onChartParameters: ((MonitoringChart) -> Unit)?,
    onChartDelete: ((MonitoringChart) -> Unit)?,
    onEditLayout: (() -> Unit)?,
) {
    if (onChartParameters == null || onChartDelete == null || onEditLayout == null) {
        return
    }
    var showMenu by remember { mutableStateOf(false) }
    var menuAnchor by remember { mutableStateOf(Offset.Zero) }
    Box(
        modifier =
            Modifier
                .fillMaxSize()
                .pointerInput(chart.id) {
                    detectTapGestures(
                        onLongPress = { anchor ->
                            menuAnchor = anchor
                            showMenu = true
                        },
                    )
                },
    ) {
        if (showMenu) {
            Box(
                modifier =
                    Modifier
                        .offset {
                            IntOffset(menuAnchor.x.roundToInt(), menuAnchor.y.roundToInt())
                        }.size(1.dp),
            ) {
                MonitoringChartMenu(
                    actions =
                        MonitoringChartMenuActions(
                            onParameters = { onChartParameters(chart) },
                            onEdit = onEditLayout,
                            onDelete = { onChartDelete(chart) },
                        ),
                    onDismiss = { showMenu = false },
                )
            }
        }
    }
}

@Composable
private fun BoxScope.MonitoringFreeEditingControls(
    chartId: String,
    editor: MonitoringFreeBoundsEditor,
    dragLabel: String,
    resizeLabel: String,
    onBoundsChanged: (String, MonitoringChartBounds) -> Unit,
) {
    MonitoringChartDragSurface(
        chartId = chartId,
        onDragStart = editor::beginMove,
        onDrag = editor::update,
        onDragEnd = { total -> editor.commit(total, chartId, onBoundsChanged) },
        onDragCancel = editor::cancel,
        modifier = Modifier.matchParentSize(),
    )
    MonitoringDragHandle(
        chartId = chartId,
        label = dragLabel,
        onDragStart = editor::beginMove,
        onDrag = editor::update,
        onDragEnd = { total -> editor.commit(total, chartId, onBoundsChanged) },
        onDragCancel = editor::cancel,
        modifier = Modifier.align(Alignment.TopStart).padding(FREE_HANDLE_PADDING),
    )
    MonitoringFreeResizeHandle(
        chartId = chartId,
        label = resizeLabel,
        onDragStart = editor::beginResize,
        onDrag = editor::update,
        onDragEnd = { total -> editor.commit(total, chartId, onBoundsChanged) },
        onDragCancel = editor::cancel,
        modifier = Modifier.align(Alignment.BottomEnd).padding(FREE_HANDLE_PADDING),
    )
}

@Composable
private fun MonitoringFreeResizeHandle(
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
    val shape = RoundedCornerShape(FREE_HANDLE_CORNER_RADIUS)

    Box(
        modifier =
            modifier
                .size(FREE_HANDLE_SIZE)
                .systemGestureExclusion()
                .clip(shape)
                .background(FREE_HANDLE_BACKGROUND)
                .border(FREE_HANDLE_BORDER_WIDTH, FREE_HANDLE_BORDER, shape)
                .semantics { contentDescription = label }
                .pointerInput(chartId) {
                    var total = Offset.Zero
                    detectDragGestures(
                        onDragStart = {
                            total = Offset.Zero
                            latestOnDragStart()
                        },
                        onDrag = { change, dragAmount ->
                            change.consume()
                            total += dragAmount
                            latestOnDrag(total)
                        },
                        onDragEnd = { latestOnDragEnd(total) },
                        onDragCancel = { latestOnDragCancel() },
                    )
                },
        contentAlignment = Alignment.Center,
    ) {
        FreeResizeGripGlyph(Modifier.size(FREE_HANDLE_GLYPH_SIZE))
    }
}

@Composable
private fun FreeResizeGripGlyph(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val stroke = size.minDimension * FREE_GRIP_STROKE_FRACTION
        FREE_GRIP_LINES.forEach { (startFraction, endFraction) ->
            drawLine(
                color = FREE_HANDLE_GLYPH_COLOR,
                start = Offset(size.width * startFraction, size.height),
                end = Offset(size.width, size.height * endFraction),
                strokeWidth = stroke,
                cap = StrokeCap.Round,
            )
        }
    }
}

private val FREE_MIN_CARD_WIDTH = 96.dp
private val FREE_MIN_CARD_HEIGHT = 104.dp
private val FREE_HANDLE_PADDING = 4.dp
private val FREE_HANDLE_SIZE = 24.dp
private val FREE_HANDLE_GLYPH_SIZE = 12.dp
private val FREE_HANDLE_CORNER_RADIUS = 6.dp
private val FREE_HANDLE_BORDER_WIDTH = 1.dp
private val FREE_HANDLE_BACKGROUND = Color.Black.copy(alpha = 0.72f)
private val FREE_HANDLE_BORDER = ControlPcColors.TextSecondary.copy(alpha = 0.35f)
private val FREE_GRIP_LINES = listOf(0.35f to 0.95f, 0.68f to 0.70f, 0.95f to 0.35f)
private const val FREE_GRIP_STROKE_FRACTION = 0.12f
private val FREE_HANDLE_GLYPH_COLOR = ControlPcColors.TextPrimary.copy(alpha = 0.85f)
