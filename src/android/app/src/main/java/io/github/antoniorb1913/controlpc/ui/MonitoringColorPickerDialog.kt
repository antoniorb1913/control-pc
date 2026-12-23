package io.github.antoniorb1913.controlpc.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSliderState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.antoniorb1913.controlpc.R
import io.github.antoniorb1913.controlpc.ui.theme.ControlPcColors
import kotlin.math.roundToInt

@Composable
internal fun MonitoringColorPickerDialog(
    initialColorArgb: Long,
    onAccept: (Long) -> Unit,
    onDismiss: () -> Unit,
) {
    val initialHsv = remember(initialColorArgb) { monitoringColorToHsv(initialColorArgb) }
    var hue by remember { mutableFloatStateOf(initialHsv.hue.coerceIn(0f, HUE_MAX)) }
    var saturation by remember { mutableFloatStateOf(initialHsv.saturation.coerceIn(0f, 1f)) }
    var value by remember { mutableFloatStateOf(initialHsv.value.coerceIn(0f, 1f)) }
    val colorArgb = monitoringHsvToArgb(MonitoringHsv(hue = hue, saturation = saturation, value = value))

    MonitoringDialog(
        title = stringResource(R.string.monitoring_color_picker_title),
        onDismiss = onDismiss,
        actions = {
            InteriorTextButton(
                text = stringResource(R.string.cancel),
                onClick = onDismiss,
                accent = ControlPcColors.TextSecondary,
                compact = true,
            )
            InteriorTextButton(
                text = stringResource(R.string.monitoring_color_accept),
                onClick = { onAccept(colorArgb) },
                accent = ControlPcColors.MonitorAccent,
                compact = true,
            )
        },
    ) {
        Box(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .height(30.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Brush.horizontalGradient(monitoringGradient(colorArgb))),
        )
        ColorSliders(
            hue = hue,
            saturation = saturation,
            value = value,
            onHueChange = { hue = it },
            onSaturationChange = { saturation = it },
            onValueChange = { value = it },
        )
    }
}

@Composable
private fun ColorSliders(
    hue: Float,
    saturation: Float,
    value: Float,
    onHueChange: (Float) -> Unit,
    onSaturationChange: (Float) -> Unit,
    onValueChange: (Float) -> Unit,
) {
    val sliders =
        listOf(
            ColorSliderSpec(
                label = stringResource(R.string.monitoring_color_hue),
                valueLabel = "${hue.roundToInt()}°",
                value = hue,
                valueRange = 0f..HUE_MAX,
                onValueChange = onHueChange,
                testTag = HUE_SLIDER_TEST_TAG,
            ),
            ColorSliderSpec(
                label = stringResource(R.string.monitoring_color_saturation),
                valueLabel = "${(saturation * PERCENT_MAX).roundToInt()} %",
                value = saturation,
                valueRange = 0f..1f,
                onValueChange = onSaturationChange,
                testTag = SATURATION_SLIDER_TEST_TAG,
            ),
            ColorSliderSpec(
                label = stringResource(R.string.monitoring_color_value),
                valueLabel = "${(value * PERCENT_MAX).roundToInt()} %",
                value = value,
                valueRange = 0f..1f,
                onValueChange = onValueChange,
                testTag = VALUE_SLIDER_TEST_TAG,
            ),
        )

    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        if (maxWidth >= COLOR_SLIDER_ROW_MIN_WIDTH) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(SLIDER_GAP),
                verticalAlignment = Alignment.Top,
            ) {
                sliders.forEach { spec ->
                    ColorSlider(spec = spec, modifier = Modifier.weight(1f))
                }
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(SLIDER_GAP)) {
                sliders.forEach { spec -> ColorSlider(spec = spec) }
            }
        }
    }
}

private data class ColorSliderSpec(
    val label: String,
    val valueLabel: String,
    val value: Float,
    val valueRange: ClosedFloatingPointRange<Float>,
    val onValueChange: (Float) -> Unit,
    val testTag: String,
)

@Composable
private fun ColorSlider(
    spec: ColorSliderSpec,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        Row(modifier = Modifier.fillMaxWidth()) {
            Text(text = spec.label, modifier = Modifier.weight(1f))
            Text(text = spec.valueLabel)
        }
        val sliderState =
            rememberSliderState(
                value = spec.value,
                steps = 0,
                trackRange = spec.valueRange,
            )
        Slider(
            state = sliderState,
            onValueChange = { newValue ->
                sliderState.value = newValue
                spec.onValueChange(newValue)
            },
            modifier = Modifier.testTag(spec.testTag),
        )
    }
}

private val COLOR_SLIDER_ROW_MIN_WIDTH = 480.dp
private val SLIDER_GAP = 16.dp
private const val HUE_MAX = 360f
private const val PERCENT_MAX = 100f
private const val HUE_SLIDER_TEST_TAG = "monitoring-color-hue"
private const val SATURATION_SLIDER_TEST_TAG = "monitoring-color-saturation"
private const val VALUE_SLIDER_TEST_TAG = "monitoring-color-value"
