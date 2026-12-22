package io.github.antoniorb1913.controlpc.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.test.espresso.Espresso
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.antoniorb1913.controlpc.monitoring.MonitoringAction
import io.github.antoniorb1913.controlpc.monitoring.MonitoringChart
import io.github.antoniorb1913.controlpc.monitoring.MonitoringChartBounds
import io.github.antoniorb1913.controlpc.monitoring.MonitoringChartType
import io.github.antoniorb1913.controlpc.monitoring.MonitoringDocument
import io.github.antoniorb1913.controlpc.monitoring.MonitoringProfile
import io.github.antoniorb1913.controlpc.monitoring.MonitoringReducer
import io.github.antoniorb1913.controlpc.monitoring.MonitoringUiState
import io.github.antoniorb1913.controlpc.monitoring.SensorHistorySample
import io.github.antoniorb1913.controlpc.monitoring.withMonitoringVolumeSensors
import io.github.antoniorb1913.controlpc.protocol.v1.LogicalVolume
import io.github.antoniorb1913.controlpc.protocol.v1.SensorDescriptor
import io.github.antoniorb1913.controlpc.protocol.v1.SensorReading
import io.github.antoniorb1913.controlpc.protocol.v1.SensorState
import io.github.antoniorb1913.controlpc.telemetry.TelemetryData
import io.github.antoniorb1913.controlpc.ui.theme.ControlPcTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class MonitoringScreenTest {
    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun showsEmptyProfileState() {
        setMonitoringContent(profiles = listOf(profile()))

        composeTestRule.onNodeWithText("Sin gráficos").assertIsDisplayed()
        composeTestRule.onNodeWithText("Añade un gráfico para ver un sensor del PC.").assertIsDisplayed()
        composeTestRule.onNodeWithTag("monitoring-add-chart").assertDoesNotExist()
        composeTestRule.onNodeWithTag("monitoring-empty-add-chart").assertIsDisplayed()

        composeTestRule.onNodeWithTag("monitoring-empty-add-chart").performClick()
        composeTestRule.onNodeWithTag("monitoring-sensor-search").assertIsDisplayed()
    }

    @Test
    fun showsChartValueAndDefaultScaleRange() {
        setMonitoringContent(
            profiles = listOf(profile(charts = listOf(chart()))),
            history = mapOf("cpu-temp" to historySamples()),
        )

        composeTestRule.onNodeWithText("CPU temp").assertIsDisplayed()
        composeTestRule.onNodeWithText("Línea").assertIsDisplayed()
        composeTestRule.onNodeWithText("47 °C").assertIsDisplayed()
        composeTestRule.onNodeWithTag("monitoring-add-chart").assertIsDisplayed()
        composeTestRule.onNodeWithTag("monitoring-empty-add-chart").assertDoesNotExist()
        composeTestRule.onNodeWithTag("monitoring-profile-chart-chart-1").assertIsDisplayed()
        composeTestRule.onNodeWithTag("monitoring-chart-chart-1").assertDoesNotExist()

        composeTestRule.onNodeWithTag("monitoring-profile-profile-1").performClick()

        composeTestRule.onNodeWithText("mín. 0 °C").assertIsDisplayed()
        composeTestRule.onNodeWithText("máx. 100 °C").assertIsDisplayed()
    }

    @Test
    fun showsCircularMinAndMaxWithoutLabels() {
        setMonitoringContent(
            profiles =
                listOf(
                    profile(
                        charts =
                            listOf(
                                chart(
                                    type = MonitoringChartType.Circular,
                                    title = "CCD1",
                                ),
                            ),
                    ),
                ),
            history = mapOf("cpu-temp" to historySamples()),
        )

        composeTestRule.onNodeWithText("CCD1").assertIsDisplayed()
        composeTestRule.onNodeWithText("Circular · CPU temp").assertIsDisplayed()
        composeTestRule.onNodeWithTag("monitoring-profile-chart-chart-1").assertIsDisplayed()

        composeTestRule.onNodeWithTag("monitoring-profile-profile-1").performClick()

        composeTestRule.onNodeWithText("CCD1").assertIsDisplayed()
        composeTestRule.onNodeWithText("47 °C").assertIsDisplayed()
        composeTestRule.onNodeWithText("0 °C").assertIsDisplayed()
        composeTestRule.onNodeWithText("100 °C").assertIsDisplayed()
        composeTestRule.onNodeWithText("mín. 0 °C").assertDoesNotExist()
        composeTestRule.onNodeWithText("máx. 100 °C").assertDoesNotExist()
    }

    @Test
    fun opensHistoryFromMonitoringScreen() {
        var historyOpened = false
        setMonitoringContent(
            profiles = listOf(profile(charts = listOf(chart()))),
            onOpenHistory = { historyOpened = true },
        )

        clickMonitoringAction("monitoring-history")

        composeTestRule.runOnIdle { assertTrue(historyOpened) }
    }

    @Test
    fun addsProfileFromDialog() {
        val actions = mutableListOf<MonitoringAction>()
        setMonitoringContent(profiles = listOf(profile()), onAction = { actions.add(it) })

        composeTestRule.onNodeWithTag("monitoring-add-profile").performClick()
        composeTestRule.onNodeWithText("Crear").assertIsDisplayed().performClick()

        composeTestRule.runOnIdle {
            assertEquals(
                "Perfil 2",
                actions.filterIsInstance<MonitoringAction.AddProfile>().single().name,
            )
        }
    }

    @Test
    fun renamesSelectedProfile() {
        val actions = mutableListOf<MonitoringAction>()
        setMonitoringContent(
            profiles = listOf(profile(), profile(id = "profile-2", name = "Perfil 2")),
            onAction = { actions.add(it) },
        )

        composeTestRule.onNodeWithTag("monitoring-rename-profile").performClick()
        composeTestRule.onNodeWithText("Renombrar perfil").assertIsDisplayed()
        composeTestRule.onNodeWithTag("monitoring-profile-name").performTextReplacement("Uso diario")
        composeTestRule.onNodeWithTag("monitoring-confirm-profile-name").performClick()

        composeTestRule.runOnIdle {
            assertEquals(
                MonitoringAction.RenameProfile("profile-1", "Uso diario"),
                actions.filterIsInstance<MonitoringAction.RenameProfile>().single(),
            )
        }
    }

    @Test
    fun addsChartFromSensorPickerSearch() {
        val actions = mutableListOf<MonitoringAction>()
        setMonitoringContent(
            profiles = listOf(profile(charts = listOf(chart()))),
            onAction = { actions.add(it) },
        )

        composeTestRule.onNodeWithTag("monitoring-add-chart").performClick()
        composeTestRule.onNodeWithTag("monitoring-sensor-search").performTextInput("GPU")
        composeTestRule.onNodeWithTag("monitoring-sensor-gpu-temp").performClick()

        composeTestRule.runOnIdle {
            assertEquals(
                "gpu-temp",
                actions.filterIsInstance<MonitoringAction.AddChart>().single().sensorId,
            )
        }
    }

    @Test
    fun configuresNewChartAfterSelectingSensor() {
        val actions =
            setMonitoringContentWithReducer(
                profiles = listOf(profile(charts = listOf(chart()))),
            )

        composeTestRule.onNodeWithTag("monitoring-add-chart").performClick()
        composeTestRule.onNodeWithTag("monitoring-sensor-search").performTextInput("GPU")
        composeTestRule.onNodeWithTag("monitoring-sensor-gpu-temp").performClick()

        composeTestRule.onNodeWithText("Configurar gráfico").assertIsDisplayed()
        composeTestRule.onNodeWithText("Cambiar sensor").assertDoesNotExist()
        composeTestRule.onNodeWithTag("monitoring-chart-type-Bars").performClick()
        composeTestRule.onNodeWithText("Guardar").performClick()

        composeTestRule.runOnIdle {
            val add = actions.filterIsInstance<MonitoringAction.AddChart>().single()
            val update = actions.filterIsInstance<MonitoringAction.UpdateChart>().single()
            assertEquals(add.chartId, update.chart.id)
            assertEquals(MonitoringChartType.Bars, update.chart.type)
            assertTrue(actions.none { it is MonitoringAction.RemoveChart })
        }
    }

    @Test
    fun cancellingNewChartConfigurationDiscardsIt() {
        val actions =
            setMonitoringContentWithReducer(
                profiles = listOf(profile(charts = listOf(chart()))),
            )

        composeTestRule.onNodeWithTag("monitoring-add-chart").performClick()
        composeTestRule.onNodeWithTag("monitoring-sensor-search").performTextInput("GPU")
        composeTestRule.onNodeWithTag("monitoring-sensor-gpu-temp").performClick()
        composeTestRule.onNodeWithText("Configurar gráfico").assertIsDisplayed()
        composeTestRule.onNodeWithText("Cancelar").performClick()

        composeTestRule.runOnIdle {
            val add = actions.filterIsInstance<MonitoringAction.AddChart>().single()
            val remove = actions.filterIsInstance<MonitoringAction.RemoveChart>().single()
            assertEquals(add.chartId, remove.chartId)
            assertTrue(actions.none { it is MonitoringAction.UpdateChart })
        }
        composeTestRule.onNodeWithText("Configurar gráfico").assertDoesNotExist()
        composeTestRule.onNodeWithText("GPU temp").assertDoesNotExist()
    }

    @Test
    fun removesChartFromProfileList() {
        val actions = mutableListOf<MonitoringAction>()
        setMonitoringContent(
            profiles = listOf(profile(charts = listOf(chart()))),
            onAction = { actions.add(it) },
        )

        composeTestRule.onNodeWithTag("monitoring-remove-chart-chart-1").performClick()

        composeTestRule.runOnIdle {
            assertEquals(
                "chart-1",
                actions.filterIsInstance<MonitoringAction.RemoveChart>().single().chartId,
            )
        }
    }

    @Test
    fun changesChartSensorFromParameters() {
        val actions = mutableListOf<MonitoringAction>()
        setMonitoringContent(
            profiles = listOf(profile(charts = listOf(chart()))),
            onAction = { actions.add(it) },
        )

        composeTestRule.onNodeWithTag("monitoring-profile-profile-1").performClick()
        composeTestRule.onNodeWithTag("monitoring-chart-chart-1").performTouchInput { longClick() }
        composeTestRule.onNodeWithText("Cambiar sensor").assertDoesNotExist()
        composeTestRule.onNodeWithText("Parámetros").performClick()
        composeTestRule.onNodeWithTag("monitoring-chart-min").assertTextContains("0").assertIsNotEnabled()
        composeTestRule.onNodeWithTag("monitoring-chart-max").assertTextContains("100").assertIsNotEnabled()
        composeTestRule.onNodeWithTag("monitoring-change-sensor").performClick()
        composeTestRule.onNodeWithTag("monitoring-sensor-search").performTextInput("libre")
        composeTestRule
            .onNodeWithTag("monitoring-sensor-monitoring-volume:C:free")
            .performClick()

        composeTestRule.runOnIdle {
            val updates = actions.filterIsInstance<MonitoringAction.UpdateChart>()
            assertEquals(2, updates.size)
            assertEquals("cpu-temp", updates.first().chart.sensorId)
            val update = updates.last()
            assertEquals("chart-1", update.chart.id)
            assertEquals("monitoring-volume:C:free", update.chart.sensorId)
            assertEquals(MonitoringChartType.Line, update.chart.type)
            assertEquals(0.0, update.chart.rangeMin)
            assertEquals(928.0, update.chart.rangeMax)
        }
    }

    @Test
    fun deletesChartFromLongPressMenu() {
        val actions = mutableListOf<MonitoringAction>()
        setMonitoringContent(
            profiles = listOf(profile(charts = listOf(chart()))),
            onAction = { actions.add(it) },
        )

        composeTestRule.onNodeWithTag("monitoring-profile-profile-1").performClick()
        composeTestRule.onNodeWithTag("monitoring-chart-chart-1").performTouchInput { longClick() }
        composeTestRule.onNodeWithText("Eliminar gráfico").performClick()

        composeTestRule.runOnIdle {
            assertEquals(
                "chart-1",
                actions.filterIsInstance<MonitoringAction.RemoveChart>().single().chartId,
            )
        }
    }

    @Test
    fun addsVolumeChartWithCapacityRange() {
        val actions = mutableListOf<MonitoringAction>()
        setMonitoringContent(
            profiles = listOf(profile(charts = listOf(chart()))),
            onAction = { actions.add(it) },
        )

        composeTestRule.onNodeWithTag("monitoring-add-chart").performClick()
        composeTestRule.onNodeWithTag("monitoring-sensor-search").performTextInput("libre")
        composeTestRule
            .onNodeWithTag("monitoring-sensor-monitoring-volume:C:free")
            .performClick()

        composeTestRule.runOnIdle {
            val add = actions.filterIsInstance<MonitoringAction.AddChart>().single()
            assertEquals("monitoring-volume:C:free", add.sensorId)
            assertEquals(0.0, add.rangeMin)
            assertEquals(928.0, add.rangeMax)
        }
    }

    @Test
    fun showsCapacityRangeLabelsOnCircularChart() {
        setMonitoringContent(
            profiles =
                listOf(
                    profile(
                        charts =
                            listOf(
                                chart(
                                    sensorId = "monitoring-volume:C:free",
                                    type = MonitoringChartType.Circular,
                                    rangeMin = 0.0,
                                    rangeMax = 928.0,
                                ),
                            ),
                    ),
                ),
            history = mapOf("monitoring-volume:C:free" to historySamples()),
        )

        composeTestRule.onNodeWithTag("monitoring-profile-profile-1").performClick()

        composeTestRule.onNodeWithText("C:\\ libre").assertIsDisplayed()
        composeTestRule.onNodeWithText("389 GB").assertIsDisplayed()
        composeTestRule.onNodeWithText("0 MB").assertIsDisplayed()
        composeTestRule.onNodeWithText("928 GB").assertIsDisplayed()
    }

    @Test
    fun changesChartTypeAndTitleFromParameters() {
        val actions = mutableListOf<MonitoringAction>()
        setMonitoringContent(
            profiles = listOf(profile(charts = listOf(chart()))),
            onAction = { actions.add(it) },
        )

        composeTestRule.onNodeWithTag("monitoring-profile-profile-1").performClick()
        composeTestRule.onNodeWithTag("monitoring-chart-chart-1").performTouchInput { longClick() }
        composeTestRule.onNodeWithText("Parámetros").performClick()
        composeTestRule.onNodeWithText("Eliminar gráfico").assertDoesNotExist()
        composeTestRule
            .onNodeWithTag("monitoring-chart-type-Bars")
            .performSemanticsAction(SemanticsActions.OnClick)
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("monitoring-chart-type-Bars").assertIsSelected()
        composeTestRule.onNodeWithTag("monitoring-chart-title").performTextInput("TEMP CPU")
        composeTestRule.onNodeWithText("Guardar").performClick()

        composeTestRule.runOnIdle {
            val update = actions.filterIsInstance<MonitoringAction.UpdateChart>().single()
            assertEquals(MonitoringChartType.Bars, update.chart.type)
            assertEquals("TEMP CPU", update.chart.title)
        }
    }

    @Test
    fun editsLayoutFromLongPressMenu() {
        setMonitoringContent(profiles = listOf(profile(charts = listOf(chart()))))

        composeTestRule.onNodeWithTag("monitoring-profile-profile-1").performClick()
        composeTestRule.onNodeWithTag("monitoring-chart-chart-1").performTouchInput { longClick() }
        composeTestRule.onNodeWithText("Editar").performClick()

        composeTestRule.onNodeWithContentDescription("Mover gráfico").assertIsDisplayed()
        composeTestRule.onNodeWithContentDescription("Redimensionar gráfico").assertIsDisplayed()

        composeTestRule.onNodeWithTag("monitoring-layout-done").performClick()
        composeTestRule.onNodeWithContentDescription("Mover gráfico").assertDoesNotExist()
    }

    @Test
    fun exitsEditModeWithBackBeforeLeavingFullScreen() {
        setMonitoringContent(profiles = listOf(profile(charts = listOf(chart()))))

        composeTestRule.onNodeWithTag("monitoring-profile-profile-1").performClick()
        composeTestRule.onNodeWithTag("monitoring-chart-chart-1").performTouchInput { longClick() }
        composeTestRule.onNodeWithText("Editar").performClick()
        composeTestRule.onNodeWithContentDescription("Mover gráfico").assertIsDisplayed()

        Espresso.pressBack()

        composeTestRule.onNodeWithTag("monitoring-presentation").assertIsDisplayed()
        composeTestRule.onNodeWithContentDescription("Mover gráfico").assertDoesNotExist()

        Espresso.pressBack()

        composeTestRule.onNodeWithTag("monitoring-add-chart").assertIsDisplayed()
    }

    @Test
    fun firstTapSelectsProfileAndSecondOpensViewer() {
        setStatefulMonitoringContent(
            profiles =
                listOf(
                    profile(),
                    profile(
                        id = "profile-2",
                        name = "Perfil 2",
                        charts =
                            listOf(
                                chart(
                                    id = "chart-2",
                                    sensorId = "gpu-temp",
                                    title = "TEMP GPU",
                                ),
                            ),
                    ),
                ),
        )

        composeTestRule.onNodeWithTag("monitoring-profile-profile-2").performClick()
        composeTestRule.onNodeWithTag("monitoring-presentation").assertDoesNotExist()
        composeTestRule.onNodeWithTag("monitoring-profile-chart-chart-2").assertIsDisplayed()
        composeTestRule.onNodeWithText("Línea · GPU temp").assertIsDisplayed()
        composeTestRule.onNodeWithText("TEMP GPU").assertIsDisplayed()

        composeTestRule.onNodeWithTag("monitoring-profile-profile-2").performClick()
        composeTestRule.onNodeWithTag("monitoring-presentation").assertIsDisplayed()
        composeTestRule.onNodeWithText("TEMP GPU").assertIsDisplayed()
    }

    @Test
    fun resizesOnlyTheTouchedChartInFreeLayout() {
        val actions = mutableListOf<MonitoringAction>()
        setMonitoringContent(
            profiles =
                listOf(
                    profile(
                        charts =
                            listOf(
                                chart(
                                    id = "chart-1",
                                    bounds = MonitoringChartBounds(0f, 0f, 0.5f, 0.5f),
                                ),
                                chart(
                                    id = "chart-2",
                                    sensorId = "gpu-temp",
                                    bounds = MonitoringChartBounds(0.5f, 0f, 0.5f, 0.5f),
                                ),
                            ),
                    ),
                ),
            onAction = { actions.add(it) },
        )

        composeTestRule.onNodeWithTag("monitoring-profile-profile-1").performClick()
        composeTestRule.onNodeWithTag("monitoring-chart-chart-1").performTouchInput { longClick() }
        composeTestRule.onNodeWithText("Editar").performClick()
        composeTestRule
            .onAllNodesWithContentDescription("Redimensionar gráfico")[0]
            .performTouchInput {
                swipe(
                    start = center,
                    end = center + Offset(120f, 120f),
                    durationMillis = 500,
                )
            }

        composeTestRule.runOnIdle {
            val update = actions.filterIsInstance<MonitoringAction.UpdateChartBounds>().single()
            assertEquals("chart-1", update.chartId)
            assertTrue(update.bounds.width > 0.5f)
            assertTrue(update.bounds.height > 0.5f)
        }
    }

    @Test
    fun movesChartDraggingFromAnyPointOfCardInFreeLayout() {
        val actions = mutableListOf<MonitoringAction>()
        setMonitoringContent(
            profiles =
                listOf(
                    profile(
                        charts =
                            listOf(
                                chart(
                                    id = "chart-1",
                                    bounds = MonitoringChartBounds(0f, 0f, 0.5f, 0.5f),
                                ),
                                chart(
                                    id = "chart-2",
                                    sensorId = "gpu-temp",
                                    bounds = MonitoringChartBounds(0.5f, 0f, 0.5f, 0.5f),
                                ),
                            ),
                    ),
                ),
            onAction = { actions.add(it) },
        )

        composeTestRule.onNodeWithTag("monitoring-profile-profile-1").performClick()
        composeTestRule.onNodeWithTag("monitoring-chart-chart-1").performTouchInput { longClick() }
        composeTestRule.onNodeWithText("Editar").performClick()
        composeTestRule.onNodeWithTag("monitoring-chart-chart-1").performTouchInput {
            swipe(
                start = center,
                end = center + Offset(90f, 60f),
                durationMillis = 500,
            )
        }

        composeTestRule.runOnIdle {
            val update = actions.filterIsInstance<MonitoringAction.UpdateChartBounds>().single()
            assertEquals("chart-1", update.chartId)
            assertTrue(update.bounds.left > 0f)
            assertTrue(update.bounds.top > 0f)
        }
    }

    @Test
    fun opensProfileChartsFullScreenAndReturnsWithBack() {
        setMonitoringContent(
            profiles = listOf(profile(charts = listOf(chart()))),
            history = mapOf("cpu-temp" to historySamples()),
        )

        composeTestRule.onNodeWithTag("monitoring-profile-profile-1").performClick()

        composeTestRule.onNodeWithTag("monitoring-presentation").assertIsDisplayed()
        composeTestRule.onNodeWithTag("monitoring-add-chart").assertDoesNotExist()
        composeTestRule.onNodeWithText("CPU temp").assertIsDisplayed()

        Espresso.pressBack()

        composeTestRule.onNodeWithTag("monitoring-add-chart").assertIsDisplayed()
    }

    @Test
    fun confirmsProfileDeletion() {
        val actions = mutableListOf<MonitoringAction>()
        setMonitoringContent(
            profiles = listOf(profile(), profile(id = "profile-2", name = "Perfil 2")),
            onAction = { actions.add(it) },
        )

        composeTestRule.onNodeWithTag("monitoring-delete-profile").performClick()
        composeTestRule
            .onNodeWithText("Se borrarán el perfil y sus gráficos guardados en este móvil.")
            .assertIsDisplayed()
        composeTestRule.onNodeWithTag("monitoring-confirm-delete-profile").performClick()

        composeTestRule.runOnIdle {
            assertTrue(actions.contains(MonitoringAction.DeleteProfile))
        }
    }

    @Test
    fun exportsProfilesFromTransferDialog() {
        var exported = false
        setMonitoringContent(
            profiles = listOf(profile()),
            onExportProfiles = { exported = true },
        )

        clickMonitoringAction("monitoring-transfer-profiles")
        composeTestRule.onNodeWithText("Transferir perfiles").assertIsDisplayed()
        composeTestRule.onNodeWithTag("monitoring-export-profiles").assertIsDisplayed().performClick()
        composeTestRule.runOnIdle { assertTrue(exported) }
    }

    @Test
    fun importsProfilesFromTransferDialog() {
        var imported = false
        setMonitoringContent(
            profiles = listOf(profile()),
            onImportProfiles = { imported = true },
        )

        clickMonitoringAction("monitoring-transfer-profiles")
        composeTestRule.onNodeWithText("Transferir perfiles").assertIsDisplayed()
        composeTestRule.onNodeWithTag("monitoring-import-profiles").assertIsDisplayed().performClick()
        composeTestRule.runOnIdle { assertTrue(imported) }
    }

    private fun setMonitoringContent(
        profiles: List<MonitoringProfile>,
        history: Map<String, List<SensorHistorySample>> = emptyMap(),
        onAction: (MonitoringAction) -> Unit = {},
        onOpenHistory: () -> Unit = {},
        onExportProfiles: () -> Unit = {},
        onImportProfiles: () -> Unit = {},
    ) {
        composeTestRule.setContent {
            ControlPcTheme {
                MonitoringScreen(
                    state = ControlPcUiState(loaded = true, telemetryData = telemetryData()),
                    monitoringState =
                        MonitoringUiState(
                            loaded = true,
                            profiles = profiles,
                            selectedProfileId = profiles.first().id,
                            history = history,
                        ),
                    onAction = onAction,
                    onBack = {},
                    onDismissMessage = {},
                    onOpenHistory = onOpenHistory,
                    onExportProfiles = onExportProfiles,
                    onImportProfiles = onImportProfiles,
                )
            }
        }
    }

    private fun setStatefulMonitoringContent(profiles: List<MonitoringProfile>) {
        composeTestRule.setContent {
            var selectedProfileId by remember { mutableStateOf(profiles.first().id) }
            ControlPcTheme {
                MonitoringScreen(
                    state = ControlPcUiState(loaded = true, telemetryData = telemetryData()),
                    monitoringState =
                        MonitoringUiState(
                            loaded = true,
                            profiles = profiles,
                            selectedProfileId = selectedProfileId,
                        ),
                    onAction = { action ->
                        if (action is MonitoringAction.SelectProfile) {
                            selectedProfileId = action.profileId
                        }
                    },
                    onBack = {},
                    onDismissMessage = {},
                )
            }
        }
    }

    private fun setMonitoringContentWithReducer(
        profiles: List<MonitoringProfile>,
        history: Map<String, List<SensorHistorySample>> = emptyMap(),
    ): MutableList<MonitoringAction> {
        val actions = mutableListOf<MonitoringAction>()
        composeTestRule.setContent {
            var document by remember {
                mutableStateOf(
                    MonitoringDocument(
                        profiles = profiles,
                        selectedProfileId = profiles.first().id,
                    ),
                )
            }
            val reducer = remember { MonitoringReducer(newId = { UUID.randomUUID().toString() }) }
            ControlPcTheme {
                MonitoringScreen(
                    state = ControlPcUiState(loaded = true, telemetryData = telemetryData()),
                    monitoringState =
                        MonitoringUiState(
                            loaded = true,
                            profiles = document.profiles,
                            selectedProfileId = document.selectedProfileId,
                            history = history,
                        ),
                    onAction = { action ->
                        actions.add(action)
                        reducer.reduce(document, action)?.let { document = it }
                    },
                    onBack = {},
                    onDismissMessage = {},
                )
            }
        }
        return actions
    }

    private fun clickMonitoringAction(tag: String) {
        if (composeTestRule.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()) {
            composeTestRule.onNodeWithTag(tag).performClick()
            return
        }
        composeTestRule.onNodeWithTag("monitoring-options").performClick()
        composeTestRule.onNodeWithTag(tag).performClick()
    }

    private fun profile(
        id: String = "profile-1",
        name: String = "General",
        charts: List<MonitoringChart> = emptyList(),
    ): MonitoringProfile =
        MonitoringProfile(
            id = id,
            name = name,
            charts = charts,
            freeLayout = charts.isNotEmpty(),
        )

    private fun chart(
        id: String = "chart-1",
        sensorId: String = "cpu-temp",
        title: String? = null,
        type: MonitoringChartType = MonitoringChartType.Line,
        bounds: MonitoringChartBounds? = MonitoringChartBounds(0f, 0f, 0.5f, 0.5f),
        rangeMin: Double? = null,
        rangeMax: Double? = null,
    ): MonitoringChart =
        MonitoringChart(
            id = id,
            sensorId = sensorId,
            type = type,
            title = title,
            bounds = bounds,
            rangeMin = rangeMin,
            rangeMax = rangeMax,
        )

    private fun historySamples(): List<SensorHistorySample> =
        listOf(
            SensorHistorySample(timestampMillis = 1_000L, value = 40.0),
            SensorHistorySample(timestampMillis = 2_000L, value = 50.0),
        )

    private fun telemetryData(): TelemetryData =
        TelemetryData(
            sensors = listOf(cpuSensor(), gpuSensor()),
            readings =
                mapOf(
                    "cpu-temp" to reading("cpu-temp", 47.0),
                    "gpu-temp" to reading("gpu-temp", 60.0),
                ),
            volumes = listOf(cDrive()),
        ).withMonitoringVolumeSensors()

    private fun cDrive(): LogicalVolume =
        LogicalVolume
            .newBuilder()
            .setId("volume:C")
            .setDriveLetter("C:")
            .setLabel("Windows")
            .setFileSystem("NTFS")
            .setUsedBytes(539L * GIB)
            .setFreeBytes(389L * GIB)
            .setTotalBytes(928L * GIB)
            .build()

    private fun cpuSensor(): SensorDescriptor =
        sensor(
            id = "cpu-temp",
            name = "CPU temp",
            hardwareName = "Ryzen",
        )

    private fun gpuSensor(): SensorDescriptor =
        sensor(
            id = "gpu-temp",
            name = "GPU temp",
            hardwareName = "GeForce",
        )

    private fun sensor(
        id: String,
        name: String,
        hardwareName: String,
    ): SensorDescriptor =
        SensorDescriptor
            .newBuilder()
            .setId(id)
            .setName(name)
            .setUnit("°C")
            .setSensorType("Temperature")
            .setHardwareId(hardwareName)
            .setHardwareName(hardwareName)
            .setHardwareGroup(hardwareName)
            .build()

    private fun reading(
        id: String,
        value: Double,
    ): SensorReading =
        SensorReading
            .newBuilder()
            .setId(id)
            .setValue(value)
            .setState(SensorState.SENSOR_STATE_OK)
            .build()

    private companion object {
        const val GIB = 1024L * 1024L * 1024L
    }
}
