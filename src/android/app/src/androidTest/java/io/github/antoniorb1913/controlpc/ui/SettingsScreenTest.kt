package io.github.antoniorb1913.controlpc.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.antoniorb1913.controlpc.pairing.PairingRecord
import io.github.antoniorb1913.controlpc.ui.theme.ControlPcTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SettingsScreenTest {
    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun showsLinkedPcAndOpensConnection() {
        var connectionOpened = false
        val state =
            ControlPcUiState(
                loaded = true,
                pairing = pairingRecord(),
            )

        composeTestRule.setContent {
            ControlPcTheme {
                SettingsScreen(
                    state = state,
                    onBack = {},
                    onOpenConnection = { connectionOpened = true },
                    onOpenAndroidSettings = {},
                    onOpenBatterySettings = {},
                    onAlertWatchToggle = {},
                    onRequestNotifications = {},
                    onShowSystemBarsToggle = {},
                    onKeepScreenOnToggle = {},
                )
            }
        }

        composeTestRule.onNodeWithText("PC vinculado: PC de prueba").assertIsDisplayed()
        composeTestRule.onNodeWithText("Ajustes de Android").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("Conexión y emparejamiento").performScrollTo().performClick()
        composeTestRule.runOnIdle { assertTrue(connectionOpened) }
    }

    @Test
    fun opensAndroidSettingsAndGoesBack() {
        var androidSettingsOpened = false
        var backPressed = false
        val state = ControlPcUiState(loaded = true, pairing = pairingRecord())

        composeTestRule.setContent {
            ControlPcTheme {
                SettingsScreen(
                    state = state,
                    onBack = { backPressed = true },
                    onOpenConnection = {},
                    onOpenAndroidSettings = { androidSettingsOpened = true },
                    onOpenBatterySettings = {},
                    onAlertWatchToggle = {},
                    onRequestNotifications = {},
                    onShowSystemBarsToggle = {},
                    onKeepScreenOnToggle = {},
                )
            }
        }

        composeTestRule.onNodeWithText("Ajustes de Android").performScrollTo().performClick()
        composeTestRule.onNodeWithText("Volver").performClick()

        composeTestRule.runOnIdle {
            assertTrue(androidSettingsOpened)
            assertTrue(backPressed)
        }
    }

    @Test
    fun togglesAlertWatchWhenNotificationsAreEnabled() {
        var toggled: Boolean? = null
        val state =
            ControlPcUiState(
                loaded = true,
                pairing = pairingRecord(),
                notificationsEnabled = true,
            )

        composeTestRule.setContent {
            ControlPcTheme {
                SettingsScreen(
                    state = state,
                    onBack = {},
                    onOpenConnection = {},
                    onOpenAndroidSettings = {},
                    onOpenBatterySettings = {},
                    onAlertWatchToggle = { toggled = it },
                    onRequestNotifications = {},
                    onShowSystemBarsToggle = {},
                    onKeepScreenOnToggle = {},
                )
            }
        }

        composeTestRule.onNodeWithText("Alertas locales").assertIsDisplayed()
        composeTestRule.onNodeWithContentDescription("Modo vigilancia").performScrollTo().performClick()

        composeTestRule.runOnIdle { assertTrue(toggled == true) }
    }

    @Test
    fun requestsNotificationAccessWhenTheyAreDisabled() {
        var requested = false
        val state =
            ControlPcUiState(
                loaded = true,
                pairing = pairingRecord(),
                notificationsEnabled = false,
            )

        composeTestRule.setContent {
            ControlPcTheme {
                SettingsScreen(
                    state = state,
                    onBack = {},
                    onOpenConnection = {},
                    onOpenAndroidSettings = {},
                    onOpenBatterySettings = {},
                    onAlertWatchToggle = {},
                    onRequestNotifications = { requested = true },
                    onShowSystemBarsToggle = {},
                    onKeepScreenOnToggle = {},
                )
            }
        }

        composeTestRule.onNodeWithText("Permitir notificaciones").performScrollTo().performClick()
        composeTestRule.onNodeWithContentDescription("Modo vigilancia").performScrollTo().assertIsNotEnabled()

        composeTestRule.runOnIdle { assertTrue(requested) }
    }

    @Test
    fun disablesAlertWatchWithoutMonitorPermission() {
        val state =
            ControlPcUiState(
                loaded = true,
                pairing = pairingRecord().copy(permissions = setOf("files")),
                notificationsEnabled = true,
            )

        composeTestRule.setContent {
            ControlPcTheme {
                SettingsScreen(
                    state = state,
                    onBack = {},
                    onOpenConnection = {},
                    onOpenAndroidSettings = {},
                    onOpenBatterySettings = {},
                    onAlertWatchToggle = {},
                    onRequestNotifications = {},
                    onShowSystemBarsToggle = {},
                    onKeepScreenOnToggle = {},
                )
            }
        }

        composeTestRule
            .onNodeWithText("Este móvil no tiene permiso de monitorización. Vuelve a emparejarlo con ese permiso.")
            .performScrollTo()
            .assertIsDisplayed()
        composeTestRule.onNodeWithContentDescription("Modo vigilancia").performScrollTo().assertIsNotEnabled()
    }

    @Test
    fun offersBatteryGuidanceWhenWatchIsEnabled() {
        var batterySettingsOpened = false
        val state =
            ControlPcUiState(
                loaded = true,
                pairing = pairingRecord(),
                notificationsEnabled = true,
                alertWatchEnabled = true,
            )

        composeTestRule.setContent {
            ControlPcTheme {
                SettingsScreen(
                    state = state,
                    onBack = {},
                    onOpenConnection = {},
                    onOpenAndroidSettings = {},
                    onOpenBatterySettings = { batterySettingsOpened = true },
                    onAlertWatchToggle = {},
                    onRequestNotifications = {},
                    onShowSystemBarsToggle = {},
                    onKeepScreenOnToggle = {},
                )
            }
        }

        composeTestRule
            .onNodeWithText(
                "Para que la vigilancia siga activa después de reiniciar, permite que MonitorPro funcione en segundo plano.",
            ).performScrollTo()
            .assertIsDisplayed()
        composeTestRule.onNodeWithText("Permitir en segundo plano").performScrollTo().performClick()

        composeTestRule.runOnIdle { assertTrue(batterySettingsOpened) }
    }

    @Test
    fun hidesBatteryButtonWhenBackgroundIsAlreadyAllowed() {
        val state =
            ControlPcUiState(
                loaded = true,
                pairing = pairingRecord(),
                notificationsEnabled = true,
                alertWatchEnabled = true,
                batteryOptimizationIgnored = true,
            )

        composeTestRule.setContent {
            ControlPcTheme {
                SettingsScreen(
                    state = state,
                    onBack = {},
                    onOpenConnection = {},
                    onOpenAndroidSettings = {},
                    onOpenBatterySettings = {},
                    onAlertWatchToggle = {},
                    onRequestNotifications = {},
                    onShowSystemBarsToggle = {},
                    onKeepScreenOnToggle = {},
                )
            }
        }

        composeTestRule.onNodeWithText("Ejecución en segundo plano permitida.").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("Permitir en segundo plano").assertDoesNotExist()
    }

    @Test
    fun togglesDisplaySwitches() {
        var showSystemBarsToggled: Boolean? = null
        var keepScreenOnToggled: Boolean? = null
        val state = ControlPcUiState(loaded = true, pairing = pairingRecord())

        composeTestRule.setContent {
            ControlPcTheme {
                SettingsScreen(
                    state = state,
                    onBack = {},
                    onOpenConnection = {},
                    onOpenAndroidSettings = {},
                    onOpenBatterySettings = {},
                    onAlertWatchToggle = {},
                    onRequestNotifications = {},
                    onShowSystemBarsToggle = { showSystemBarsToggled = it },
                    onKeepScreenOnToggle = { keepScreenOnToggled = it },
                )
            }
        }

        composeTestRule.onNodeWithText("Barras del sistema").performScrollTo().assertIsDisplayed()
        composeTestRule
            .onNodeWithContentDescription("Mostrar siempre las barras")
            .performScrollTo()
            .performClick()
        composeTestRule.onNodeWithText("Modo tablero").performScrollTo().assertIsDisplayed()
        composeTestRule
            .onNodeWithContentDescription("Mantener la pantalla encendida")
            .performScrollTo()
            .performClick()

        composeTestRule.runOnIdle {
            assertTrue(showSystemBarsToggled == true)
            assertTrue(keepScreenOnToggled == true)
        }
    }

    private fun pairingRecord(): PairingRecord =
        PairingRecord(
            host = "198.51.100.20",
            port = 54444,
            fingerprint = "0123456789abcdef".repeat(4),
            pcName = "PC de prueba",
            deviceId = "A".repeat(22),
            deviceName = "Móvil de prueba",
            token = "B".repeat(43),
            permissions = setOf("monitor"),
        )
}
