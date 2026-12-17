@file:Suppress("MagicNumber")

package io.github.antoniorb1913.controlpc.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.antoniorb1913.controlpc.R
import io.github.antoniorb1913.controlpc.history.HistoryRange
import io.github.antoniorb1913.controlpc.history.HistoryUiState
import io.github.antoniorb1913.controlpc.monitoring.MonitoringProfile
import io.github.antoniorb1913.controlpc.protocol.v1.SensorDescriptor
import io.github.antoniorb1913.controlpc.ui.theme.ControlPcColors

@Composable
internal fun HistoryScreen(
    state: ControlPcUiState,
    profile: MonitoringProfile?,
    historyState: HistoryUiState,
    onRangeSelected: (HistoryRange) -> Unit,
    onRetry: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val sensors = state.telemetryData?.sensors.orEmpty()
    val sensorsById = remember(sensors) { sensors.associateBy { it.id } }

    Box(
        modifier =
            modifier
                .fillMaxSize()
                .testTag("history-screen"),
    ) {
        DashboardBackdrop(Modifier.matchParentSize())
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .safeDrawingPadding()
                    .padding(horizontal = SCREEN_HORIZONTAL_PADDING, vertical = SCREEN_VERTICAL_PADDING),
        ) {
            HistoryTopBar(profileName = profile?.name, onBack = onBack)
            if (profile == null) {
                HistoryLoading(Modifier.fillMaxWidth().weight(1f))
                return@Column
            }

            if (profile.charts.isNotEmpty()) {
                Spacer(modifier = Modifier.height(TOP_GAP))
                HistoryRangeSelector(
                    selectedRange = historyState.range,
                    onRangeSelected = onRangeSelected,
                )
            }
            Spacer(modifier = Modifier.height(TOP_GAP))

            val contentModifier = Modifier.fillMaxWidth().weight(1f)
            when {
                profile.charts.isEmpty() -> HistoryEmptyProfile(contentModifier)
                historyState.profileId != profile.id || !historyState.loaded -> {
                    HistoryLoading(contentModifier)
                }

                historyState.loading && !historyState.hasData -> HistoryLoading(contentModifier)
                historyState.failure != null && !historyState.hasData -> {
                    HistoryErrorState(
                        failure = historyState.failure,
                        onRetry = onRetry,
                        modifier = contentModifier,
                    )
                }

                !historyState.hasData -> HistoryEmptyRange(contentModifier)
                else -> {
                    HistoryDataContent(
                        historyState = historyState,
                        profile = profile,
                        sensorsById = sensorsById,
                        onRetry = onRetry,
                        modifier = contentModifier,
                    )
                }
            }
        }
    }
}

@Composable
private fun HistoryTopBar(
    profileName: String?,
    onBack: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TextButton(
            onClick = onBack,
            modifier = Modifier.testTag("history-back"),
        ) {
            Text(stringResource(R.string.back))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.history_title),
                style = MaterialTheme.typography.headlineSmall,
                color = ControlPcColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (profileName != null) {
                Text(
                    text = stringResource(R.string.history_profile_format, profileName),
                    style = MaterialTheme.typography.bodySmall,
                    color = ControlPcColors.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun HistoryRangeSelector(
    selectedRange: HistoryRange,
    onRangeSelected: (HistoryRange) -> Unit,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(RANGE_GAP),
    ) {
        HistoryRange.entries.forEach { range ->
            HistoryRangeItem(
                range = range,
                selected = range == selectedRange,
                onClick = { onRangeSelected(range) },
            )
        }
    }
}

@Composable
private fun HistoryRangeItem(
    range: HistoryRange,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(RANGE_CORNER_RADIUS)
    Box(
        modifier =
            Modifier
                .testTag("history-range-${range.cacheKey}")
                .clip(shape)
                .background(
                    if (selected) {
                        Color.White.copy(alpha = SELECTED_RANGE_BACKGROUND_ALPHA)
                    } else {
                        Color.Transparent
                    },
                ).border(
                    width = 1.dp,
                    color =
                        if (selected) {
                            ControlPcColors.Cyan.copy(alpha = SELECTED_RANGE_BORDER_ALPHA)
                        } else {
                            Color.White.copy(alpha = UNSELECTED_RANGE_BORDER_ALPHA)
                        },
                    shape = shape,
                ).selectable(
                    selected = selected,
                    onClick = onClick,
                    role = Role.RadioButton,
                ).padding(
                    horizontal = RANGE_HORIZONTAL_PADDING,
                    vertical = RANGE_VERTICAL_PADDING,
                ),
    ) {
        Text(
            text = historyRangeLabel(range),
            style = MaterialTheme.typography.bodyMedium,
            color = if (selected) ControlPcColors.TextPrimary else ControlPcColors.TextSecondary,
            maxLines = 1,
        )
    }
}

@Composable
private fun historyRangeLabel(range: HistoryRange): String =
    stringResource(
        when (range) {
            HistoryRange.OneHour -> R.string.history_range_hour
            HistoryRange.SixHours -> R.string.history_range_six_hours
            HistoryRange.TwentyFourHours -> R.string.history_range_day
            HistoryRange.SevenDays -> R.string.history_range_week
        },
    )

@Composable
private fun HistoryDataContent(
    historyState: HistoryUiState,
    profile: MonitoringProfile,
    sensorsById: Map<String, SensorDescriptor>,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxSize()) {
        if (historyState.loading) {
            HistoryUpdatingNotice()
        }
        historyState.failure?.let { failure ->
            HistoryCachedWarning(failure = failure, onRetry = onRetry)
            Spacer(modifier = Modifier.height(NOTICE_GAP))
        }
        if (historyState.cacheWarning) {
            HistoryCacheWarning()
            Spacer(modifier = Modifier.height(NOTICE_GAP))
        }
        HistoryChartGrid(
            profile = profile,
            sensorsById = sensorsById,
            historyState = historyState,
            modifier = Modifier.fillMaxWidth().weight(1f),
        )
    }
}

@Composable
private fun HistoryChartGrid(
    profile: MonitoringProfile,
    sensorsById: Map<String, SensorDescriptor>,
    historyState: HistoryUiState,
    modifier: Modifier = Modifier,
) {
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = CHART_MIN_WIDTH),
        modifier = modifier,
        contentPadding = PaddingValues(bottom = GRID_BOTTOM_PADDING),
        horizontalArrangement = Arrangement.spacedBy(CHART_GAP),
        verticalArrangement = Arrangement.spacedBy(CHART_GAP),
    ) {
        items(
            items = profile.charts,
            key = { chart -> chart.id },
        ) { chart ->
            HistoryChartCard(
                chart = chart,
                sensor = sensorsById[chart.sensorId],
                series = historyState.series[chart.sensorId],
                range = historyState.range,
            )
        }
    }
}

private val SCREEN_HORIZONTAL_PADDING = 14.dp
private val SCREEN_VERTICAL_PADDING = 10.dp
private val TOP_GAP = 8.dp
private val RANGE_GAP = 6.dp
private val RANGE_CORNER_RADIUS = 12.dp
private val RANGE_HORIZONTAL_PADDING = 12.dp
private val RANGE_VERTICAL_PADDING = 8.dp
private val CHART_MIN_WIDTH = 300.dp
private val CHART_GAP = 8.dp
private val GRID_BOTTOM_PADDING = 12.dp
private val NOTICE_GAP = 6.dp
private const val SELECTED_RANGE_BACKGROUND_ALPHA = 0.10f
private const val SELECTED_RANGE_BORDER_ALPHA = 0.55f
private const val UNSELECTED_RANGE_BORDER_ALPHA = 0.10f
