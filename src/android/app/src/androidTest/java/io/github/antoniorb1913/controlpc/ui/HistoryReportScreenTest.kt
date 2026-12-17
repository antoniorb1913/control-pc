package io.github.antoniorb1913.controlpc.ui

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.antoniorb1913.controlpc.history.HistoryFailureKind
import io.github.antoniorb1913.controlpc.history.HistoryReportFile
import io.github.antoniorb1913.controlpc.history.HistoryReportRequest
import io.github.antoniorb1913.controlpc.history.HistoryReportResult
import io.github.antoniorb1913.controlpc.history.HistoryReportUiState
import io.github.antoniorb1913.controlpc.protocol.v1.SensorDescriptor
import io.github.antoniorb1913.controlpc.ui.theme.ControlPcTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class HistoryReportScreenTest {
    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun showsInitialStateAndBackAction() {
        var backPressed = false

        setReportContent(
            onBack = { backPressed = true },
        )

        composeTestRule.onNodeWithText("Informe").assertIsDisplayed()
        composeTestRule.onNodeWithText("Ningún sensor seleccionado.").assertIsDisplayed()
        composeTestRule.onNodeWithText("Elige al menos un sensor.").assertExists()
        composeTestRule.onNodeWithTag("report-period-1h").assertIsSelected()
        composeTestRule.onNodeWithTag("report-from").assertExists()
        composeTestRule.onNodeWithTag("report-to").assertExists()
        composeTestRule.onNodeWithTag("report-generate").assertIsNotEnabled()
        composeTestRule.onNodeWithTag("report-back").performClick()

        composeTestRule.runOnIdle { assertTrue(backPressed) }
    }

    @Test
    fun selectsSensorChangesRangeAndGeneratesRequest() {
        var request: HistoryReportRequest? = null

        setReportContent(
            onGenerate = { generated -> request = generated },
        )

        composeTestRule.onNodeWithTag("report-choose-sensors").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("report-sensor-picker").assertIsDisplayed()
        composeTestRule.onNodeWithTag("report-sensor-search").performTextInput("GPU")
        composeTestRule.onNodeWithTag("report-sensor-gpu-temp").performClick()
        composeTestRule.onNodeWithTag("report-sensor-done").performClick()

        composeTestRule.onNodeWithText("GPU temp").assertExists()
        composeTestRule.onNodeWithText("Elegir sensores (1)").assertExists()
        composeTestRule.onNodeWithTag("report-period-24h").performScrollTo().performClick()
        composeTestRule
            .onNodeWithTag("report-generate")
            .performScrollTo()
            .assertIsEnabled()
            .performClick()

        composeTestRule.runOnIdle {
            val generated = request ?: error("No se generó la petición.")
            assertEquals(listOf("gpu-temp"), generated.sensors.map { sensor -> sensor.id })
            assertEquals("GPU temp", generated.sensors.single().name)
            assertEquals(24L * 60L * 60L * 1_000L, generated.toUtcMillis - generated.fromUtcMillis)
        }
    }

    @Test
    fun showsGeneratingSavedAndErrorStates() {
        val reportState =
            mutableStateOf(
                HistoryReportUiState(
                    result =
                        HistoryReportResult.Saved(
                            HistoryReportFile("Informe-ControlPC-20261217-1700.pdf", true),
                        ),
                ),
            )
        setReportContent(reportState = reportState)

        composeTestRule
            .onNodeWithText("Informe guardado en Descargas: Informe-ControlPC-20261217-1700.pdf")
            .performScrollTo()
            .assertIsDisplayed()

        composeTestRule.runOnIdle {
            reportState.value = HistoryReportUiState(generating = true)
        }
        composeTestRule.onNodeWithTag("report-generating").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("Generando informe…").performScrollTo().assertIsDisplayed()

        composeTestRule.runOnIdle {
            reportState.value = HistoryReportUiState(result = HistoryReportResult.NoData)
        }
        composeTestRule
            .onNodeWithText("Sin datos en el periodo seleccionado.")
            .performScrollTo()
            .assertIsDisplayed()

        composeTestRule.runOnIdle {
            reportState.value = HistoryReportUiState(failure = HistoryFailureKind.Network)
        }
        composeTestRule
            .onNodeWithText("No se pudo conectar con el PC. Comprueba que está abierto y en la misma red local.")
            .performScrollTo()
            .assertIsDisplayed()
    }

    private fun setReportContent(
        reportState: androidx.compose.runtime.MutableState<HistoryReportUiState> =
            mutableStateOf(HistoryReportUiState()),
        onBack: () -> Unit = {},
        onGenerate: (HistoryReportRequest) -> Unit = {},
    ) {
        composeTestRule.setContent {
            ControlPcTheme {
                HistoryReportScreen(
                    sensors = listOf(cpuSensor(), gpuSensor()),
                    reportState = reportState.value,
                    onBack = onBack,
                    onGenerate = onGenerate,
                    onResetReport = {},
                )
            }
        }
    }

    private fun cpuSensor(): SensorDescriptor =
        sensor(
            id = "cpu-temp",
            name = "CPU temp",
            hardwareId = "cpu",
            hardwareName = "CPU",
        )

    private fun gpuSensor(): SensorDescriptor =
        sensor(
            id = "gpu-temp",
            name = "GPU temp",
            hardwareId = "gpu",
            hardwareName = "GPU",
        )

    private fun sensor(
        id: String,
        name: String,
        hardwareId: String,
        hardwareName: String,
    ): SensorDescriptor =
        SensorDescriptor
            .newBuilder()
            .setId(id)
            .setName(name)
            .setUnit("°C")
            .setSensorType("Temperature")
            .setHardwareId(hardwareId)
            .setHardwareName(hardwareName)
            .setHardwareGroup(hardwareId)
            .build()
}
