@file:Suppress("MagicNumber")

package io.github.antoniorb1913.controlpc.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.antoniorb1913.controlpc.R
import io.github.antoniorb1913.controlpc.history.HistoryPoint
import io.github.antoniorb1913.controlpc.history.HistoryRange
import io.github.antoniorb1913.controlpc.history.HistorySeries
import io.github.antoniorb1913.controlpc.monitoring.MonitoringChart
import io.github.antoniorb1913.controlpc.monitoring.MonitoringResolvedRange
import io.github.antoniorb1913.controlpc.monitoring.SensorHistorySample
import io.github.antoniorb1913.controlpc.monitoring.resolveMonitoringRange
import io.github.antoniorb1913.controlpc.protocol.v1.SensorDescriptor
import io.github.antoniorb1913.controlpc.ui.theme.ControlPcColors

@Composable
internal fun HistoryChartCard(
    chart: MonitoringChart,
    sensor: SensorDescriptor?,
    series: HistorySeries?,
    range: HistoryRange,
    modifier: Modifier = Modifier,
) {
    val points = series?.points.orEmpty()
    val unit = sensor?.unit?.trim().orEmpty()
    val title = monitoringChartTitle(chart, sensor)
    val colors = remember(chart.colorArgb) { monitoringGradient(chart.colorArgb) }
    val axisRange =
        remember(chart.rangeMin, chart.rangeMax, points, unit) {
            if (points.isEmpty()) {
                null
            } else {
                resolveMonitoringRange(chart, historyRangeSamples(points), null, unit)
            }
        }
    val shape = RoundedCornerShape(CHART_CORNER_RADIUS)

    Column(
        modifier =
            modifier
                .testTag("history-chart-${chart.id}")
                .clip(shape)
                .background(Color.Black)
                .border(
                    width = CHART_BORDER_WIDTH,
                    color = Color(chart.colorArgb).copy(alpha = CHART_BORDER_ALPHA),
                    shape = shape,
                ).padding(CHART_PADDING),
        verticalArrangement = Arrangement.spacedBy(CHART_CONTENT_GAP),
    ) {
        HistoryChartHeader(
            title = title,
            latestValue = formatMonitoringValue(points.lastOrNull()?.average, unit),
        )
        if (series == null || points.isEmpty() || axisRange == null) {
            Box(
                modifier = Modifier.fillMaxWidth().height(CHART_PLOT_HEIGHT),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(R.string.history_chart_no_data),
                    color = ControlPcColors.TextSecondary,
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center,
                )
            }
        } else {
            HistoryChartPlot(
                chartId = chart.id,
                series = series,
                range = axisRange,
                colors = colors,
            )
            HistoryChartTimeLabels(series = series, range = range)
            HistoryChartFooter(points = points, unit = unit)
        }
    }
}

@Composable
private fun HistoryChartHeader(
    title: String,
    latestValue: String,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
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
        Column(
            modifier = Modifier.padding(start = CHART_HEADER_GAP),
            horizontalAlignment = Alignment.End,
        ) {
            Text(
                text = stringResource(R.string.history_chart_latest),
                style = MaterialTheme.typography.labelSmall,
                color = ControlPcColors.TextSecondary,
                maxLines = 1,
            )
            Text(
                text = latestValue,
                style = MaterialTheme.typography.titleMedium,
                color = ControlPcColors.TextPrimary,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun HistoryChartPlot(
    chartId: String,
    series: HistorySeries,
    range: MonitoringResolvedRange,
    colors: List<Color>,
) {
    Canvas(
        modifier =
            Modifier
                .fillMaxWidth()
                .height(CHART_PLOT_HEIGHT)
                .testTag("history-chart-plot-$chartId"),
    ) {
        drawHistorySeries(series = series, range = range, colors = colors)
    }
}

@Composable
private fun HistoryChartTimeLabels(
    series: HistorySeries,
    range: HistoryRange,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = formatHistoryAxisTime(series.fromUtcMillis, range),
            style = MaterialTheme.typography.labelSmall,
            color = ControlPcColors.TextSecondary,
            maxLines = 1,
        )
        Text(
            text = formatHistoryAxisTime(series.toUtcMillis, range),
            style = MaterialTheme.typography.labelSmall,
            color = ControlPcColors.TextSecondary,
            maxLines = 1,
        )
    }
}

@Composable
private fun HistoryChartFooter(
    points: List<HistoryPoint>,
    unit: String,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text =
                "${stringResource(R.string.monitoring_history_min)} " +
                    formatMonitoringValue(points.minOf { it.minimum }, unit, rangeLabel = true),
            style = MaterialTheme.typography.labelSmall,
            color = ControlPcColors.TextSecondary,
            maxLines = 1,
        )
        Text(
            text =
                "${stringResource(R.string.monitoring_history_max)} " +
                    formatMonitoringValue(points.maxOf { it.maximum }, unit, rangeLabel = true),
            style = MaterialTheme.typography.labelSmall,
            color = ControlPcColors.TextSecondary,
            maxLines = 1,
        )
    }
}

private fun historyRangeSamples(points: List<HistoryPoint>): List<SensorHistorySample> =
    points.flatMap { point ->
        listOf(
            SensorHistorySample(timestampMillis = point.startUtcMillis, value = point.minimum),
            SensorHistorySample(timestampMillis = point.startUtcMillis, value = point.maximum),
        )
    }

private fun DrawScope.drawHistorySeries(
    series: HistorySeries,
    range: MonitoringResolvedRange,
    colors: List<Color>,
) {
    val points = series.points
    val windowMillis = series.toUtcMillis - series.fromUtcMillis

    if (points.isEmpty() || windowMillis <= 0L || range.max <= range.min) {
        return
    }

    val verticalPadding = size.height * LINE_VERTICAL_PADDING_FRACTION
    val drawableHeight = (size.height - verticalPadding * 2f).coerceAtLeast(1f)

    fun xOf(timestampMillis: Long): Float =
        (
            ((timestampMillis - series.fromUtcMillis).toFloat() / windowMillis.toFloat())
                .coerceIn(0f, 1f) * size.width
        )

    fun yOf(value: Double): Float {
        val fraction =
            ((value - range.min) / (range.max - range.min)).toFloat().coerceIn(0f, 1f)
        return size.height - verticalPadding - fraction * drawableHeight
    }

    drawHistoryBand(points = points, xOf = ::xOf, yOf = ::yOf, colors = colors)

    val averagePoints =
        points.map { point ->
            Offset(x = xOf(point.startUtcMillis), y = yOf(point.average))
        }
    if (averagePoints.size == 1) {
        drawCircle(
            color = colors.first(),
            radius = LINE_POINT_RADIUS_DP.toPx(),
            center = averagePoints.first(),
        )
        return
    }

    val linePath =
        Path().apply {
            moveTo(averagePoints.first().x, averagePoints.first().y)
            averagePoints.drop(1).forEach { point -> lineTo(point.x, point.y) }
        }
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

private fun DrawScope.drawHistoryBand(
    points: List<HistoryPoint>,
    xOf: (Long) -> Float,
    yOf: (Double) -> Float,
    colors: List<Color>,
) {
    if (points.size == 1) {
        val point = points.first()
        val x = xOf(point.startUtcMillis)
        drawLine(
            color = colors.last().copy(alpha = BAND_SINGLE_POINT_ALPHA),
            start = Offset(x, yOf(point.minimum)),
            end = Offset(x, yOf(point.maximum)),
            strokeWidth = BAND_SINGLE_POINT_WIDTH_DP.toPx(),
            cap = StrokeCap.Round,
        )
        return
    }

    val bandPath =
        Path().apply {
            moveTo(xOf(points.first().startUtcMillis), yOf(points.first().maximum))
            points.drop(1).forEach { point ->
                lineTo(xOf(point.startUtcMillis), yOf(point.maximum))
            }
            points.asReversed().forEach { point ->
                lineTo(xOf(point.startUtcMillis), yOf(point.minimum))
            }
            close()
        }
    drawPath(
        path = bandPath,
        color = colors.last().copy(alpha = BAND_ALPHA),
    )
}

private val CHART_CORNER_RADIUS = 18.dp
private val CHART_BORDER_WIDTH = 1.dp
private val CHART_PADDING = 10.dp
private val CHART_HEADER_GAP = 8.dp
private val CHART_CONTENT_GAP = 4.dp
private val CHART_PLOT_HEIGHT = 150.dp
private val LINE_WIDTH_DP = 2.dp
private val LINE_POINT_RADIUS_DP = 3.dp
private val BAND_SINGLE_POINT_WIDTH_DP = 5.dp
private const val CHART_BORDER_ALPHA = 0.45f
private const val LINE_VERTICAL_PADDING_FRACTION = 0.06f
private const val BAND_ALPHA = 0.16f
private const val BAND_SINGLE_POINT_ALPHA = 0.22f
