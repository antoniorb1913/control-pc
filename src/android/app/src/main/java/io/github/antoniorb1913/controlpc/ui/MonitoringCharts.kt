// Las fracciones de dibujo van inline para poder leer la geometría de cada gráfico.
@file:Suppress("MagicNumber")

package io.github.antoniorb1913.controlpc.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.antoniorb1913.controlpc.R
import io.github.antoniorb1913.controlpc.dashboard.formatSensorNumber
import io.github.antoniorb1913.controlpc.monitoring.MONITORING_HISTORY_WINDOW_MILLIS
import io.github.antoniorb1913.controlpc.monitoring.MonitoringChart
import io.github.antoniorb1913.controlpc.monitoring.MonitoringChartType
import io.github.antoniorb1913.controlpc.monitoring.MonitoringResolvedRange
import io.github.antoniorb1913.controlpc.monitoring.SensorHistorySample
import io.github.antoniorb1913.controlpc.monitoring.monitoringHistoryMinMax
import io.github.antoniorb1913.controlpc.monitoring.monitoringUsesFullScale
import io.github.antoniorb1913.controlpc.monitoring.resolveMonitoringRange
import io.github.antoniorb1913.controlpc.protocol.v1.SensorDescriptor
import io.github.antoniorb1913.controlpc.protocol.v1.SensorReading
import io.github.antoniorb1913.controlpc.ui.theme.ControlPcColors
import java.util.Locale
import kotlin.math.abs

@Composable
internal fun MonitoringChartCard(
    chart: MonitoringChart,
    sensor: SensorDescriptor?,
    reading: SensorReading?,
    history: List<SensorHistorySample>,
    editing: Boolean,
    modifier: Modifier = Modifier,
    presentation: Boolean = false,
) {
    val currentValue = reading.monitoringCurrentValue()
    val unit = sensor?.unit?.trim().orEmpty()
    val range = resolveMonitoringRange(chart, history, currentValue, unit)
    val useRangeLabels =
        (chart.rangeMin != null && chart.rangeMax != null) || monitoringUsesFullScale(unit)
    val minMax =
        if (history.isEmpty()) {
            null
        } else if (useRangeLabels) {
            range.min to range.max
        } else {
            monitoringHistoryMinMax(history)
        }
    val gradientColors = monitoringGradient(chart.colorArgb)
    val baseColor = Color(chart.colorArgb)
    val shape = RoundedCornerShape(CHART_CORNER_RADIUS)
    val title = monitoringChartTitle(chart, sensor)

    Box(
        modifier =
            modifier
                .testTag("monitoring-chart-${chart.id}")
                .clip(shape)
                .monitoringChartSurface(presentation, baseColor, shape),
    ) {
        MonitoringChartContent(
            chart = chart,
            title = title,
            currentValue = currentValue,
            unit = unit,
            history = history,
            range = range,
            gradientColors = gradientColors,
            minMax = minMax,
            editing = editing,
        )
    }
}

@Composable
internal fun monitoringChartTitle(
    chart: MonitoringChart,
    sensor: SensorDescriptor?,
): String =
    chart.title?.trim().orEmpty().ifEmpty {
        sensor?.name?.trim().orEmpty().ifEmpty {
            stringResource(R.string.monitoring_sensor_unavailable)
        }
    }

@Composable
private fun MonitoringChartContent(
    chart: MonitoringChart,
    title: String,
    currentValue: Double?,
    unit: String,
    history: List<SensorHistorySample>,
    range: MonitoringResolvedRange,
    gradientColors: List<Color>,
    minMax: Pair<Double, Double>?,
    editing: Boolean,
) {
    Column(
        modifier = Modifier.fillMaxSize().padding(CHART_CONTENT_PADDING),
        verticalArrangement = Arrangement.spacedBy(CHART_CONTENT_GAP),
    ) {
        if (chart.type == MonitoringChartType.Circular) {
            MonitoringCircularGauge(
                title = title,
                currentValue = currentValue,
                unit = unit,
                range = range,
                colors = gradientColors,
                minMax = minMax,
                editing = editing,
                modifier = Modifier.fillMaxWidth().weight(1f),
            )
        } else {
            ChartHeader(
                title = title,
                valueText = formatMonitoringValue(currentValue, unit),
                editing = editing,
            )
            MonitoringPlot(
                chart = chart,
                history = history,
                range = range,
                gradientColors = gradientColors,
                modifier = Modifier.fillMaxWidth().weight(1f),
            )
        }
        if (!editing && chart.type != MonitoringChartType.Circular) {
            ChartFooter(minMax = minMax, unit = unit)
        }
    }
}

private fun Modifier.monitoringChartSurface(
    presentation: Boolean,
    baseColor: Color,
    shape: RoundedCornerShape,
): Modifier =
    if (presentation) {
        this
    } else {
        this
            .background(Color.Black)
            .border(
                width = CHART_BORDER_WIDTH,
                color = baseColor.copy(alpha = CHART_BORDER_ALPHA),
                shape = shape,
            )
    }

@Composable
private fun ChartHeader(
    title: String,
    valueText: String,
    editing: Boolean,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(start = if (editing) CHART_EDIT_HEADER_START else 0.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Text(
            text = title,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.titleSmall,
            color = ControlPcColors.TextPrimary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(modifier = Modifier.width(CHART_HEADER_VALUE_GAP))
        Text(
            text = valueText,
            style = MaterialTheme.typography.titleMedium,
            color = ControlPcColors.TextPrimary,
            maxLines = 1,
        )
    }
}

@Composable
private fun ChartFooter(
    minMax: Pair<Double, Double>?,
    unit: String,
) {
    if (minMax == null) {
        Text(
            text = stringResource(R.string.monitoring_no_history),
            style = MaterialTheme.typography.labelSmall,
            color = ControlPcColors.TextSecondary,
            maxLines = 1,
        )
        return
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text =
                "${stringResource(R.string.monitoring_history_min)} " +
                    formatMonitoringValue(minMax.first, unit, rangeLabel = true),
            style = MaterialTheme.typography.labelSmall,
            color = ControlPcColors.TextSecondary,
            maxLines = 1,
        )
        Text(
            text =
                "${stringResource(R.string.monitoring_history_max)} " +
                    formatMonitoringValue(minMax.second, unit, rangeLabel = true),
            style = MaterialTheme.typography.labelSmall,
            color = ControlPcColors.TextSecondary,
            maxLines = 1,
        )
    }
}

@Composable
private fun MonitoringPlot(
    chart: MonitoringChart,
    history: List<SensorHistorySample>,
    range: MonitoringResolvedRange,
    gradientColors: List<Color>,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        when (chart.type) {
            MonitoringChartType.Circular -> Unit

            MonitoringChartType.Bars -> {
                drawMonitoringBars(history = history, range = range, colors = gradientColors)
            }

            MonitoringChartType.Line -> {
                drawMonitoringLine(history = history, range = range, colors = gradientColors)
            }
        }
    }
}

private fun DrawScope.drawMonitoringBars(
    history: List<SensorHistorySample>,
    range: MonitoringResolvedRange,
    colors: List<Color>,
) {
    val bucketCount =
        (size.width / BAR_TARGET_SLOT_WIDTH.toPx())
            .toInt()
            .coerceIn(MIN_BAR_BUCKET_COUNT, MAX_BAR_BUCKET_COUNT)
    val slotWidth = size.width / bucketCount
    val barWidth = slotWidth * BAR_WIDTH_FRACTION
    for (index in 0 until bucketCount) {
        val left = index * slotWidth + (slotWidth - barWidth) / 2f
        drawRoundRect(
            color = ControlPcColors.Track,
            topLeft = Offset(left, 0f),
            size = Size(barWidth, size.height),
            cornerRadius = CornerRadius(barWidth / 2f),
        )
    }
    if (history.isEmpty() || range.max <= range.min) {
        return
    }

    val latest = history.last().timestampMillis
    val windowStart = latest - MONITORING_HISTORY_WINDOW_MILLIS
    val bucketDuration = MONITORING_HISTORY_WINDOW_MILLIS / bucketCount
    val sums = FloatArray(bucketCount)
    val counts = IntArray(bucketCount)
    history.forEach { sample ->
        if (sample.timestampMillis >= windowStart) {
            val index =
                ((sample.timestampMillis - windowStart) / bucketDuration)
                    .toInt()
                    .coerceIn(0, bucketCount - 1)
            sums[index] += sample.value.toFloat()
            counts[index] += 1
        }
    }

    counts.forEachIndexed { index, count ->
        if (count == 0) {
            return@forEachIndexed
        }
        val fraction =
            ((sums[index] / count - range.min.toFloat()) / (range.max - range.min).toFloat())
                .coerceIn(0f, 1f)
        val barHeight = fraction * size.height
        if (barHeight <= 0f) {
            return@forEachIndexed
        }

        val left = index * slotWidth + (slotWidth - barWidth) / 2f
        val top = size.height - barHeight
        drawRoundRect(
            brush =
                Brush.verticalGradient(
                    colors = colors,
                    startY = top,
                    endY = size.height,
                ),
            topLeft = Offset(left, top),
            size = Size(barWidth, barHeight),
            cornerRadius = CornerRadius(barWidth / 2f),
        )
    }
}

private fun DrawScope.drawMonitoringLine(
    history: List<SensorHistorySample>,
    range: MonitoringResolvedRange,
    colors: List<Color>,
) {
    if (history.isEmpty() || range.max <= range.min) {
        return
    }

    val latest = history.last().timestampMillis
    val windowStart = latest - MONITORING_HISTORY_WINDOW_MILLIS
    val samples = history.filter { it.timestampMillis >= windowStart }
    if (samples.isEmpty()) {
        return
    }

    val verticalPadding = size.height * LINE_VERTICAL_PADDING_FRACTION
    val drawableHeight = (size.height - verticalPadding * 2f).coerceAtLeast(1f)
    val points =
        samples.map { sample ->
            val x =
                (
                    (sample.timestampMillis - windowStart).toFloat() /
                        MONITORING_HISTORY_WINDOW_MILLIS.toFloat()
                ).coerceIn(0f, 1f) * size.width
            val fraction =
                ((sample.value - range.min) / (range.max - range.min)).toFloat().coerceIn(0f, 1f)
            val y = size.height - verticalPadding - fraction * drawableHeight
            Offset(x, y)
        }

    drawMonitoringLines(points = points, colors = colors)
}

private fun DrawScope.drawMonitoringLines(
    points: List<Offset>,
    colors: List<Color>,
) {
    if (points.size < 2) {
        drawCircle(
            color = colors.first(),
            radius = LINE_POINT_RADIUS_DP.toPx(),
            center = points.first(),
        )
        return
    }

    val linePath =
        Path().apply {
            moveTo(points.first().x, points.first().y)
            points.drop(1).forEach { point -> lineTo(point.x, point.y) }
        }
    val areaPath =
        Path().apply {
            moveTo(points.first().x, size.height)
            points.forEach { point -> lineTo(point.x, point.y) }
            lineTo(points.last().x, size.height)
            close()
        }

    drawPath(
        path = areaPath,
        brush =
            Brush.verticalGradient(
                colors = listOf(colors[1].copy(alpha = LINE_FILL_ALPHA), Color.Transparent),
                startY = 0f,
                endY = size.height,
            ),
    )
    drawPath(
        path = linePath,
        brush =
            Brush.linearGradient(
                colors = listOf(colors.first(), colors.last()),
                start = Offset(0f, 0f),
                end = Offset(size.width, size.height),
            ),
        style = Stroke(width = LINE_WIDTH_DP.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
    )
}

internal fun formatMonitoringValue(
    value: Double?,
    unit: String,
    rangeLabel: Boolean = false,
    locale: Locale = Locale.getDefault(),
): String {
    if (value == null || !value.isFinite()) {
        return DASH
    }
    val normalizedUnit = unit.trim()
    val toMegabytes = rangeLabel && normalizedUnit.equals("GB", ignoreCase = true) && abs(value) < 1.0
    val displayValue = if (toMegabytes) value * GIBIBYTES_TO_MEBIBYTES else value
    val displayUnit = if (toMegabytes) "MB" else unit
    val number = formatSensorNumber(displayValue, displayUnit, locale)
    return if (displayUnit.isBlank()) number else "$number $displayUnit"
}

private val CHART_CORNER_RADIUS = 18.dp
private val CHART_BORDER_WIDTH = 1.dp
private val CHART_CONTENT_PADDING = 10.dp
private val CHART_EDIT_HEADER_START = 30.dp
private val CHART_HEADER_VALUE_GAP = 6.dp
private val CHART_CONTENT_GAP = 4.dp
private val LINE_WIDTH_DP = 2.dp
private val LINE_POINT_RADIUS_DP = 3.dp
private const val CHART_BORDER_ALPHA = 0.45f
private const val DASH = "—"
private val BAR_TARGET_SLOT_WIDTH = 14.dp
private const val MIN_BAR_BUCKET_COUNT = 15
private const val MAX_BAR_BUCKET_COUNT = 30
private const val BAR_WIDTH_FRACTION = 0.64f
private const val LINE_VERTICAL_PADDING_FRACTION = 0.06f
private const val LINE_FILL_ALPHA = 0.24f
private const val GIBIBYTES_TO_MEBIBYTES = 1024.0
