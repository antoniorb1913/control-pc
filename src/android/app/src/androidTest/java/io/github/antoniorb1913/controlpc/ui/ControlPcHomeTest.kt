package io.github.antoniorb1913.controlpc.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.antoniorb1913.controlpc.pairing.PairingRecord
import io.github.antoniorb1913.controlpc.telemetry.TelemetryConnectionState
import io.github.antoniorb1913.controlpc.ui.theme.ControlPcTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ControlPcHomeTest {
    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun showsPairingCardWhenThereIsNoPairedPc() {
        composeTestRule.setContent {
            ControlPcTheme {
                ControlPcHome(
                    state =
                        ControlPcUiState(
                            loaded = true,
                            deviceName = "Móvil de prueba",
                            localNetworkPermissionGranted = true,
                        ),
                    cameraPermissionDenied = false,
                    onDeviceNameChange = {},
                    onScanQr = {},
                    onRequestLocalNetwork = {},
                    onOpenSettings = {},
                    onUnpair = {},
                    onDismissMessage = {},
                )
            }
        }

        composeTestRule.onNodeWithText("Conecta este móvil con tu PC").assertIsDisplayed()
        composeTestRule.onNodeWithText("Escanear QR").assertIsDisplayed()
    }

    @Test
    fun showsConnectionAndSensorCountWhenConnected() {
        composeTestRule.setContent {
            ControlPcTheme {
                ControlPcHome(
                    state =
                        ControlPcUiState(
                            loaded = true,
                            pairing = testRecord(),
                            deviceName = "Móvil de prueba",
                            localNetworkPermissionGranted = true,
                            connection = TelemetryConnectionState.Connected("Control PC"),
                            sensorCount = 221,
                            telemetryStatus =
                                TelemetryServiceStatusUi(
                                    availability = TelemetryServiceAvailabilityUi.Available,
                                    message = "",
                                ),
                        ),
                    cameraPermissionDenied = false,
                    onDeviceNameChange = {},
                    onScanQr = {},
                    onRequestLocalNetwork = {},
                    onOpenSettings = {},
                    onUnpair = {},
                    onDismissMessage = {},
                )
            }
        }

        composeTestRule.onNodeWithText("PC vinculado").assertIsDisplayed()
        composeTestRule.onNodeWithText("Conectado").assertIsDisplayed()
        composeTestRule.onNodeWithText("221 sensores").assertIsDisplayed()
    }

    private fun testRecord(): PairingRecord =
        PairingRecord(
            host = "192.168.1.20",
            port = 5443,
            fingerprint = "0123456789abcdef".repeat(4),
            pcName = "Control PC",
            deviceId = "A".repeat(22),
            deviceName = "Móvil de prueba",
            token = "B".repeat(43),
            permissions = setOf("monitor"),
        )
}
