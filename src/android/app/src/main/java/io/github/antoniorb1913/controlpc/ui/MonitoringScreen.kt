package io.github.antoniorb1913.controlpc.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.antoniorb1913.controlpc.R
import io.github.antoniorb1913.controlpc.monitoring.MONITORING_MAX_CHARTS_PER_PROFILE
import io.github.antoniorb1913.controlpc.monitoring.MONITORING_MAX_PROFILES
import io.github.antoniorb1913.controlpc.monitoring.MonitoringAction
import io.github.antoniorb1913.controlpc.monitoring.MonitoringProfile
import io.github.antoniorb1913.controlpc.monitoring.MonitoringUiState
import io.github.antoniorb1913.controlpc.monitoring.monitoringVolumeDefaultRange
import io.github.antoniorb1913.controlpc.protocol.v1.SensorDescriptor
import io.github.antoniorb1913.controlpc.protocol.v1.SensorReading
import io.github.antoniorb1913.controlpc.ui.theme.ControlPcColors
import java.util.UUID

private class MonitoringScreenUiState {
    var showAddProfile by mutableStateOf(false)
    var showRenameProfile by mutableStateOf(false)
    var showDeleteProfile by mutableStateOf(false)
    var showSensorPicker by mutableStateOf(false)
    var showTransferProfiles by mutableStateOf(false)
    var configuringNewChartId by mutableStateOf<String?>(null)
    var presentingProfileId by mutableStateOf<String?>(null)
    val snackbarHostState = SnackbarHostState()

    fun onProfileChanged() {
        showRenameProfile = false
        showSensorPicker = false
        showDeleteProfile = false
        showTransferProfiles = false
    }

    companion object {
        val saver: Saver<MonitoringScreenUiState, Any> =
            listSaver(
                save = { state ->
                    listOf<Any>(
                        state.showAddProfile,
                        state.showDeleteProfile,
                        state.showSensorPicker,
                        state.presentingProfileId.orEmpty(),
                        state.showRenameProfile,
                        state.configuringNewChartId.orEmpty(),
                        state.showTransferProfiles,
                    )
                },
                restore = { values ->
                    MonitoringScreenUiState().apply {
                        showAddProfile = values[0] as Boolean
                        showDeleteProfile = values[1] as Boolean
                        showSensorPicker = values[2] as Boolean
                        presentingProfileId = (values[3] as String).ifEmpty { null }
                        showRenameProfile = values[4] as Boolean
                        configuringNewChartId = (values.getOrNull(5) as? String).orEmpty().ifEmpty { null }
                        showTransferProfiles = (values.getOrNull(6) as? Boolean) ?: false
                    }
                },
            )
    }
}

@Composable
internal fun MonitoringScreen(
    state: ControlPcUiState,
    monitoringState: MonitoringUiState,
    onAction: (MonitoringAction) -> Unit,
    onBack: () -> Unit,
    onDismissMessage: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenHistory: () -> Unit = {},
    onExportProfiles: () -> Unit = {},
    onImportProfiles: () -> Unit = {},
) {
    val ui = rememberSaveable(saver = MonitoringScreenUiState.saver) { MonitoringScreenUiState() }
    val selectedProfile =
        monitoringState.profiles.firstOrNull { it.id == monitoringState.selectedProfileId }
    val presentingProfile =
        ui.presentingProfileId?.let { id ->
            monitoringState.profiles.firstOrNull { it.id == id }
        }
    val sensors = state.telemetryData?.sensors.orEmpty()
    val readings = state.telemetryData?.readings.orEmpty()
    val sensorsById = remember(sensors) { sensors.associateBy { it.id } }

    if (presentingProfile != null) {
        MonitoringPresentationScreen(
            profile = presentingProfile,
            sensors = sensorsById,
            readings = readings,
            history = monitoringState.history,
            onAction = onAction,
            onBack = { ui.presentingProfileId = null },
            modifier = modifier,
        )
        return
    }

    LaunchedEffect(state.message) {
        val message = state.message ?: return@LaunchedEffect
        ui.snackbarHostState.showSnackbar(message)
        onDismissMessage()
    }
    LaunchedEffect(monitoringState.selectedProfileId) {
        ui.onProfileChanged()
    }

    MonitoringScreenScaffold(
        monitoringState = monitoringState,
        selectedProfile = selectedProfile,
        sensorsById = sensorsById,
        readings = readings,
        ui = ui,
        onAction = onAction,
        onBack = onBack,
        onOpenHistory = onOpenHistory,
        modifier = modifier,
    )
    MonitoringScreenDialogs(
        monitoringState = monitoringState,
        selectedProfile = selectedProfile,
        sensorsById = sensorsById,
        readings = readings,
        ui = ui,
        onAction = onAction,
        onExportProfiles = onExportProfiles,
        onImportProfiles = onImportProfiles,
    )
}

@Composable
private fun MonitoringScreenScaffold(
    monitoringState: MonitoringUiState,
    selectedProfile: MonitoringProfile?,
    sensorsById: Map<String, SensorDescriptor>,
    readings: Map<String, SensorReading>,
    ui: MonitoringScreenUiState,
    onAction: (MonitoringAction) -> Unit,
    onBack: () -> Unit,
    onOpenHistory: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        InteriorBackdrop(
            accent = ControlPcColors.MonitorAccent,
            modifier = Modifier.matchParentSize(),
        )
        val compactTopBar = maxWidth < COMPACT_TOP_BAR_MAX_WIDTH
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .safeDrawingPadding()
                    .padding(horizontal = SCREEN_HORIZONTAL_PADDING, vertical = SCREEN_VERTICAL_PADDING),
        ) {
            MonitoringTopBar(
                compact = compactTopBar,
                showHistory = monitoringState.loaded && selectedProfile != null,
                onBack = onBack,
                onOpenHistory = onOpenHistory,
            )
            Spacer(modifier = Modifier.height(if (compactTopBar) COMPACT_TOP_BAR_GAP else TOP_BAR_GAP))
            PortraitHeaderSpacing()
            MonitoringBody(
                monitoringState = monitoringState,
                selectedProfile = selectedProfile,
                sensorsById = sensorsById,
                readings = readings,
                ui = ui,
                onAction = onAction,
                onOpenHistory = onOpenHistory,
                modifier = Modifier.fillMaxWidth().weight(1f),
            )
        }
        SnackbarHost(
            hostState = ui.snackbarHostState,
            modifier =
                Modifier
                    .align(Alignment.BottomCenter)
                    .safeDrawingPadding()
                    .padding(SNACKBAR_PADDING),
        )
    }
}

@Composable
@Suppress("LongMethod")
private fun MonitoringBody(
    monitoringState: MonitoringUiState,
    selectedProfile: MonitoringProfile?,
    sensorsById: Map<String, SensorDescriptor>,
    readings: Map<String, SensorReading>,
    ui: MonitoringScreenUiState,
    onAction: (MonitoringAction) -> Unit,
    onOpenHistory: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (!monitoringState.loaded || selectedProfile == null) {
        MonitoringLoading(modifier)
        return
    }

    BoxWithConstraints(modifier = modifier) {
        val wideLayout = maxWidth >= WIDE_LAYOUT_MIN_WIDTH
        val canAddProfile = monitoringState.profiles.size < MONITORING_MAX_PROFILES
        val onSelectProfile: (String) -> Unit = { profileId ->
            val wasSelected = monitoringState.selectedProfileId == profileId
            val hasCharts =
                monitoringState.profiles.any { it.id == profileId && it.charts.isNotEmpty() }
            onAction(MonitoringAction.SelectProfile(profileId))
            if (wasSelected && hasCharts) {
                ui.presentingProfileId = profileId
            }
        }
        val profileContent: @Composable (Modifier) -> Unit = { contentModifier ->
            MonitoringProfilePanel(
                profile = selectedProfile,
                monitoringState = monitoringState,
                sensorsById = sensorsById,
                readings = readings,
                ui = ui,
                compact = !wideLayout,
                onRemoveChart = { chartId -> onAction(MonitoringAction.RemoveChart(chartId)) },
                modifier = contentModifier,
            )
        }
        if (wideLayout) {
            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.spacedBy(BODY_GAP),
            ) {
                MonitoringProfileSidebar(
                    profiles = monitoringState.profiles,
                    selectedProfileId = monitoringState.selectedProfileId,
                    canAddProfile = canAddProfile,
                    onSelectProfile = onSelectProfile,
                    onAddProfile = { ui.showAddProfile = true },
                    onTransferProfiles = { ui.showTransferProfiles = true },
                    modifier = Modifier.width(SIDEBAR_WIDTH).fillMaxHeight(),
                )
                profileContent(Modifier.weight(1f).fillMaxHeight())
            }
        } else {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(COMPACT_BODY_GAP),
            ) {
                MonitoringProfileStrip(
                    profiles = monitoringState.profiles,
                    selectedProfileId = monitoringState.selectedProfileId,
                    canAddProfile = canAddProfile,
                    canDeleteProfile = monitoringState.profiles.size > 1,
                    onSelectProfile = onSelectProfile,
                    onAddProfile = { ui.showAddProfile = true },
                    onTransferProfiles = { ui.showTransferProfiles = true },
                    onRenameProfile = { ui.showRenameProfile = true },
                    onDeleteProfile = { ui.showDeleteProfile = true },
                    onOpenHistory = onOpenHistory,
                )
                profileContent(Modifier.weight(1f).fillMaxHeight())
            }
        }
    }
}

@Composable
private fun MonitoringProfilePanel(
    profile: MonitoringProfile,
    monitoringState: MonitoringUiState,
    sensorsById: Map<String, SensorDescriptor>,
    readings: Map<String, SensorReading>,
    ui: MonitoringScreenUiState,
    compact: Boolean,
    onRemoveChart: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    MonitoringProfileContent(
        profile = profile,
        sensors = sensorsById,
        readings = readings,
        canDeleteProfile = monitoringState.profiles.size > 1,
        compact = compact,
        onRenameProfile = { ui.showRenameProfile = true },
        onDeleteProfile = { ui.showDeleteProfile = true },
        onRemoveChart = onRemoveChart,
        onAddChart = { ui.showSensorPicker = true },
        modifier = modifier,
    )
}

@Composable
@Suppress("LongMethod")
private fun MonitoringScreenDialogs(
    monitoringState: MonitoringUiState,
    selectedProfile: MonitoringProfile?,
    sensorsById: Map<String, SensorDescriptor>,
    readings: Map<String, SensorReading>,
    ui: MonitoringScreenUiState,
    onAction: (MonitoringAction) -> Unit,
    onExportProfiles: () -> Unit,
    onImportProfiles: () -> Unit,
) {
    if (ui.showTransferProfiles) {
        MonitoringTransferProfilesDialog(
            onExport = {
                ui.showTransferProfiles = false
                onExportProfiles()
            },
            onImport = {
                ui.showTransferProfiles = false
                onImportProfiles()
            },
            onDismiss = { ui.showTransferProfiles = false },
        )
    }
    if (ui.showAddProfile) {
        MonitoringAddProfileDialog(
            profiles = monitoringState.profiles,
            onAdd = { name ->
                onAction(MonitoringAction.AddProfile(name))
                ui.showAddProfile = false
            },
            onDismiss = { ui.showAddProfile = false },
        )
    }
    if (ui.showRenameProfile && selectedProfile != null) {
        MonitoringRenameProfileDialog(
            profile = selectedProfile,
            profiles = monitoringState.profiles,
            onRename = { name ->
                onAction(MonitoringAction.RenameProfile(selectedProfile.id, name))
                ui.showRenameProfile = false
            },
            onDismiss = { ui.showRenameProfile = false },
        )
    }
    if (ui.showDeleteProfile && selectedProfile != null) {
        MonitoringDeleteProfileDialog(
            profileName = selectedProfile.name,
            onConfirm = {
                onAction(MonitoringAction.DeleteProfile)
                ui.showDeleteProfile = false
            },
            onDismiss = { ui.showDeleteProfile = false },
        )
    }
    if (ui.showSensorPicker) {
        MonitoringAddChartDialog(
            sensors = sensorsById.values.toList(),
            readings = readings,
            ui = ui,
            onAction = onAction,
        )
    }
    MonitoringNewChartConfigDialog(
        monitoringState = monitoringState,
        selectedProfile = selectedProfile,
        sensorsById = sensorsById,
        readings = readings,
        ui = ui,
        onAction = onAction,
    )
}

@Composable
private fun MonitoringAddChartDialog(
    sensors: List<SensorDescriptor>,
    readings: Map<String, SensorReading>,
    ui: MonitoringScreenUiState,
    onAction: (MonitoringAction) -> Unit,
) {
    MonitoringSensorPickerDialog(
        title = stringResource(R.string.monitoring_add_chart),
        sensors = sensors,
        onSelect = { sensorId ->
            val chartId = UUID.randomUUID().toString()
            val range = monitoringVolumeDefaultRange(sensorId, readings)
            onAction(
                MonitoringAction.AddChart(
                    sensorId = sensorId,
                    rangeMin = range?.min,
                    rangeMax = range?.max,
                    chartId = chartId,
                ),
            )
            ui.configuringNewChartId = chartId
            ui.showSensorPicker = false
        },
        onDismiss = { ui.showSensorPicker = false },
    )
}

@Composable
private fun MonitoringNewChartConfigDialog(
    monitoringState: MonitoringUiState,
    selectedProfile: MonitoringProfile?,
    sensorsById: Map<String, SensorDescriptor>,
    readings: Map<String, SensorReading>,
    ui: MonitoringScreenUiState,
    onAction: (MonitoringAction) -> Unit,
) {
    val chart =
        ui.configuringNewChartId?.let { chartId ->
            selectedProfile?.charts?.firstOrNull { it.id == chartId }
        } ?: return
    MonitoringChartConfigDialog(
        chart = chart,
        sensor = sensorsById[chart.sensorId],
        currentValue = readings[chart.sensorId].monitoringCurrentValue(),
        history = monitoringState.history[chart.sensorId].orEmpty(),
        onSave = { updated ->
            onAction(MonitoringAction.UpdateChart(updated))
            ui.configuringNewChartId = null
        },
        onDismiss = {
            // El gráfico se creó al elegir el sensor; cancelar la configuración descarta el alta.
            onAction(MonitoringAction.RemoveChart(chart.id))
            ui.configuringNewChartId = null
        },
    )
}

@Composable
private fun MonitoringProfileHeader(
    profileName: String,
    canDeleteProfile: Boolean,
    onRenameProfile: () -> Unit,
    onDeleteProfile: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = profileName,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.titleLarge,
            color = ControlPcColors.TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        InteriorTextButton(
            text = stringResource(R.string.monitoring_profile_rename),
            onClick = onRenameProfile,
            accent = ControlPcColors.MonitorAccent,
            compact = true,
            modifier = Modifier.testTag("monitoring-rename-profile"),
        )
        if (canDeleteProfile) {
            InteriorTextButton(
                text = stringResource(R.string.monitoring_profile_delete),
                onClick = onDeleteProfile,
                accent = ControlPcColors.Error,
                compact = true,
                modifier = Modifier.testTag("monitoring-delete-profile"),
            )
        }
    }
}

@Composable
private fun MonitoringProfileContent(
    profile: MonitoringProfile,
    sensors: Map<String, SensorDescriptor>,
    readings: Map<String, SensorReading>,
    canDeleteProfile: Boolean,
    compact: Boolean,
    onRenameProfile: () -> Unit,
    onDeleteProfile: () -> Unit,
    onRemoveChart: (String) -> Unit,
    onAddChart: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxSize()) {
        if (!compact) {
            MonitoringProfileHeader(
                profileName = profile.name,
                canDeleteProfile = canDeleteProfile,
                onRenameProfile = onRenameProfile,
                onDeleteProfile = onDeleteProfile,
            )
        }
        if (profile.charts.isEmpty()) {
            MonitoringEmptyProfile(
                onAddChart = onAddChart,
                modifier = Modifier.fillMaxWidth().weight(1f),
            )
        } else {
            Column(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(bottom = BOARD_BOTTOM_PADDING),
                verticalArrangement =
                    Arrangement.spacedBy(
                        if (compact) {
                            COMPACT_CHART_LIST_GAP
                        } else {
                            CHART_LIST_GAP
                        },
                    ),
            ) {
                profile.charts.forEach { chart ->
                    MonitoringProfileChartRow(
                        chart = chart,
                        sensor = sensors[chart.sensorId],
                        reading = readings[chart.sensorId],
                        onRemoveChart = { onRemoveChart(chart.id) },
                    )
                }
                MonitoringAddChartButton(
                    enabled = profile.charts.size < MONITORING_MAX_CHARTS_PER_PROFILE,
                    onClick = onAddChart,
                    modifier = Modifier.padding(top = PROFILE_CHART_ADD_TOP_GAP),
                )
            }
        }
    }
}

@Composable
private fun MonitoringEmptyProfile(
    onAddChart: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(modifier, contentAlignment = Alignment.Center) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            MonitoringIllustration(Modifier.size(EMPTY_ILLUSTRATION_SIZE))
            Spacer(modifier = Modifier.height(EMPTY_TEXT_GAP))
            Text(
                text = stringResource(R.string.monitoring_empty_title),
                style = MaterialTheme.typography.titleMedium,
                color = ControlPcColors.TextPrimary,
            )
            Spacer(modifier = Modifier.height(EMPTY_SUBTITLE_GAP))
            Text(
                text = stringResource(R.string.monitoring_empty_text),
                style = MaterialTheme.typography.bodyMedium,
                color = ControlPcColors.TextSecondary,
            )
            Spacer(modifier = Modifier.height(EMPTY_BUTTON_GAP))
            InteriorTextButton(
                text = stringResource(R.string.monitoring_add_chart),
                onClick = onAddChart,
                accent = ControlPcColors.MonitorAccent,
                compact = true,
                modifier = Modifier.testTag("monitoring-empty-add-chart"),
            )
        }
    }
}

@Composable
private fun MonitoringLoading(modifier: Modifier = Modifier) {
    Box(modifier, contentAlignment = Alignment.Center) {
        Text(
            text = stringResource(R.string.monitoring_loading),
            style = MaterialTheme.typography.bodyLarge,
            color = ControlPcColors.TextSecondary,
        )
    }
}

private val SCREEN_HORIZONTAL_PADDING = 14.dp
private val SCREEN_VERTICAL_PADDING = 10.dp
private val TOP_BAR_GAP = 6.dp
private val COMPACT_TOP_BAR_GAP = 18.dp
private val BODY_GAP = 10.dp
private val COMPACT_BODY_GAP = 20.dp
private val COMPACT_CHART_LIST_GAP = 12.dp
private val PROFILE_CHART_ADD_TOP_GAP = 4.dp
private val SIDEBAR_WIDTH = 150.dp
private val BOARD_BOTTOM_PADDING = 10.dp
private val CHART_LIST_GAP = 8.dp
private val SNACKBAR_PADDING = 16.dp
private val EMPTY_ILLUSTRATION_SIZE = 96.dp
private val EMPTY_TEXT_GAP = 14.dp
private val EMPTY_SUBTITLE_GAP = 6.dp
private val EMPTY_BUTTON_GAP = 8.dp
private val COMPACT_TOP_BAR_MAX_WIDTH = 600.dp
private val WIDE_LAYOUT_MIN_WIDTH = 560.dp
