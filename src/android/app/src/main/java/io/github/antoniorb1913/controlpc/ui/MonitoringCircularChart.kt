// Las proporciones del anillo y del texto se agrupan en constantes para ajustarlas sin tocar la geometría.
@file:Suppress("MagicNumber")

package io.github.antoniorb1913.controlpc.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.sp
import io.github.antoniorb1913.controlpc.R
import io.github.antoniorb1913.controlpc.dashboard.formatSensorNumber
import io.github.antoniorb1913.controlpc.monitoring.MonitoringResolvedRange
import io.github.antoniorb1913.controlpc.monitoring.monitoringGaugeProgress
import io.github.antoniorb1913.controlpc.ui.theme.ControlPcColors

@Composable
internal fun MonitoringCircularGauge(
    title: String,
    currentValue: Double?,
    unit: String,
    range: MonitoringResolvedRange,
    colors: List<Color>,
    minMax: Pair<Double, Double>?,
    editing: Boolean,
    modifier: Modifier = Modifier,
) {
    val active = currentValue != null
    val valueColor = if (active) ControlPcColors.TextPrimary else ControlPcColors.TextSecondary
    val labelColor = if (active) colors.first() else ControlPcColors.TextSecondary
    val valueText = circularValueText(currentValue, unit)
    BoxWithConstraints(modifier = modifier, contentAlignment = Alignment.Center) {
        val gaugeSize = minOf(maxWidth, maxHeight)
        val textStyles = circularGaugeTextStyles(title, valueText, gaugeSize)
        Box(modifier = Modifier.size(gaugeSize), contentAlignment = Alignment.Center) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawDashboardGauge(
                    progress = monitoringGaugeProgress(currentValue, range),
                    trackColor = ControlPcColors.Track,
                    progressBrush =
                        Brush.sweepGradient(
                            colors = colors,
                            center = center,
                        ),
                )
            }
            CircularGaugeCenter(
                title = title,
                valueText = valueText,
                titleStyle = textStyles.title,
                valueStyle = textStyles.value,
                titleColor = labelColor,
                valueColor = valueColor,
                modifier = Modifier.widthIn(max = gaugeSize * CIRCULAR_TEXT_MAX_WIDTH_FRACTION),
            )
            if (!editing) {
                CircularGaugeMinMax(
                    minMax = minMax,
                    unit = unit,
                    gaugeSize = gaugeSize,
                )
            }
        }
    }
}

private data class CircularGaugeTextStyles(
    val title: TextStyle,
    val value: TextStyle,
)

@Composable
private fun circularGaugeTextStyles(
    title: String,
    valueText: AnnotatedString,
    gaugeSize: Dp,
): CircularGaugeTextStyles {
    val titleBaseStyle = MaterialTheme.typography.labelLarge
    val valueBaseStyle = MaterialTheme.typography.titleLarge
    val measurer = rememberTextMeasurer()
    val maxWidthPx =
        with(LocalDensity.current) {
            (gaugeSize * CIRCULAR_TEXT_MAX_WIDTH_FRACTION).toPx()
        }
    val desiredTitleFont =
        (gaugeSize.value * CIRCULAR_TITLE_FONT_FRACTION)
            .coerceIn(CIRCULAR_MIN_TITLE_FONT_SP, CIRCULAR_MAX_TITLE_FONT_SP)
    val desiredValueFont =
        (gaugeSize.value * CIRCULAR_VALUE_FONT_FRACTION)
            .coerceIn(CIRCULAR_MIN_VALUE_FONT_SP, CIRCULAR_MAX_VALUE_FONT_SP)
    val titleWidth =
        measurer
            .measure(
                text = AnnotatedString(title),
                style = titleBaseStyle.copy(fontSize = desiredTitleFont.sp),
                maxLines = 1,
                softWrap = false,
            ).size.width
    val valueWidth =
        measurer
            .measure(
                text = valueText,
                style = valueBaseStyle.copy(fontSize = desiredValueFont.sp),
                maxLines = 1,
                softWrap = false,
            ).size.width
    val titleFont =
        fitCircularFontSize(desiredTitleFont, titleWidth, maxWidthPx)
            .coerceAtLeast(CIRCULAR_MIN_TITLE_FONT_SP)
    val valueFont = fitCircularFontSize(desiredValueFont, valueWidth, maxWidthPx)
    return CircularGaugeTextStyles(
        title =
            titleBaseStyle.copy(
                fontSize = titleFont.sp,
                lineHeight = (titleFont * CIRCULAR_LINE_HEIGHT_FACTOR).sp,
            ),
        value =
            valueBaseStyle.copy(
                fontSize = valueFont.sp,
                lineHeight = (valueFont * CIRCULAR_LINE_HEIGHT_FACTOR).sp,
            ),
    )
}

private fun fitCircularFontSize(
    desiredFont: Float,
    measuredWidthPx: Int,
    maxWidthPx: Float,
): Float =
    if (measuredWidthPx <= 0 || maxWidthPx <= 0f || measuredWidthPx <= maxWidthPx) {
        desiredFont
    } else {
        desiredFont * (maxWidthPx / measuredWidthPx) * CIRCULAR_TEXT_FIT_MARGIN
    }

@Composable
private fun CircularGaugeCenter(
    title: String,
    valueText: AnnotatedString,
    titleStyle: TextStyle,
    valueStyle: TextStyle,
    titleColor: Color,
    valueColor: Color,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = title,
            style = titleStyle,
            color = titleColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = valueText,
            style = valueStyle,
            color = valueColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            softWrap = false,
        )
    }
}

@Composable
private fun BoxScope.CircularGaugeMinMax(
    minMax: Pair<Double, Double>?,
    unit: String,
    gaugeSize: Dp,
) {
    val fontSize =
        (gaugeSize.value * CIRCULAR_MIN_MAX_FONT_FRACTION)
            .coerceIn(CIRCULAR_MIN_MIN_MAX_FONT_SP, CIRCULAR_MAX_MIN_MAX_FONT_SP)
    val style =
        MaterialTheme.typography.labelSmall.copy(
            fontSize = fontSize.sp,
            lineHeight = (fontSize * CIRCULAR_LINE_HEIGHT_FACTOR).sp,
        )
    if (minMax == null) {
        Text(
            text = stringResource(R.string.monitoring_no_history),
            modifier =
                Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = gaugeSize * CIRCULAR_LABEL_BOTTOM_PADDING_FRACTION)
                    .widthIn(max = gaugeSize * CIRCULAR_NO_HISTORY_MAX_WIDTH_FRACTION),
            style = style,
            color = ControlPcColors.TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
        return
    }
    Text(
        text = formatMonitoringValue(minMax.first, unit, rangeLabel = true),
        modifier =
            Modifier
                .align(Alignment.BottomStart)
                .padding(
                    start = gaugeSize * CIRCULAR_LABEL_HORIZONTAL_PADDING_FRACTION,
                    bottom = gaugeSize * CIRCULAR_LABEL_BOTTOM_PADDING_FRACTION,
                ).widthIn(max = gaugeSize * CIRCULAR_LABEL_MAX_WIDTH_FRACTION),
        style = style,
        color = ControlPcColors.TextSecondary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
    Text(
        text = formatMonitoringValue(minMax.second, unit, rangeLabel = true),
        modifier =
            Modifier
                .align(Alignment.BottomEnd)
                .padding(
                    end = gaugeSize * CIRCULAR_LABEL_HORIZONTAL_PADDING_FRACTION,
                    bottom = gaugeSize * CIRCULAR_LABEL_BOTTOM_PADDING_FRACTION,
                ).widthIn(max = gaugeSize * CIRCULAR_LABEL_MAX_WIDTH_FRACTION),
        style = style,
        color = ControlPcColors.TextSecondary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        textAlign = TextAlign.End,
    )
}

private fun circularValueText(
    currentValue: Double?,
    unit: String,
): AnnotatedString =
    buildAnnotatedString {
        append(currentValue?.let { formatSensorNumber(it, unit) } ?: CIRCULAR_DASH)
        if (unit.isNotBlank()) {
            append(" ")
            withStyle(SpanStyle(color = ControlPcColors.TextSecondary)) { append(unit) }
        }
    }

private const val CIRCULAR_TITLE_FONT_FRACTION = 0.1f
private const val CIRCULAR_VALUE_FONT_FRACTION = 0.19f
private const val CIRCULAR_MIN_MAX_FONT_FRACTION = 0.06f
private const val CIRCULAR_MIN_TITLE_FONT_SP = 12f
private const val CIRCULAR_MAX_TITLE_FONT_SP = 36f
private const val CIRCULAR_MIN_VALUE_FONT_SP = 20f
private const val CIRCULAR_MAX_VALUE_FONT_SP = 76f
private const val CIRCULAR_MIN_MIN_MAX_FONT_SP = 12f
private const val CIRCULAR_MAX_MIN_MAX_FONT_SP = 18f
private const val CIRCULAR_LINE_HEIGHT_FACTOR = 1.15f
private const val CIRCULAR_TEXT_MAX_WIDTH_FRACTION = 0.76f
private const val CIRCULAR_TEXT_FIT_MARGIN = 0.98f
private const val CIRCULAR_LABEL_HORIZONTAL_PADDING_FRACTION = 0.09f
private const val CIRCULAR_LABEL_BOTTOM_PADDING_FRACTION = 0.015f
private const val CIRCULAR_LABEL_MAX_WIDTH_FRACTION = 0.4f
private const val CIRCULAR_NO_HISTORY_MAX_WIDTH_FRACTION = 0.8f
private const val CIRCULAR_DASH = "—"
