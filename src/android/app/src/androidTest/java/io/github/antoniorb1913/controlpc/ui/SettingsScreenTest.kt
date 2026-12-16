package io.github.antoniorb1913.controlpc.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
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
                )
            }
        }

        composeTestRule.onNodeWithText("PC vinculado: PC de prueba").assertIsDisplayed()
        composeTestRule.onNodeWithText("Ajustes de Android").assertIsDisplayed()
        composeTestRule.onNodeWithText("Conexión y emparejamiento").performClick()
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
                )
            }
        }

        composeTestRule.onNodeWithText("Ajustes de Android").performClick()
        composeTestRule.onNodeWithText("Volver").performClick()

        composeTestRule.runOnIdle {
            assertTrue(androidSettingsOpened)
            assertTrue(backPressed)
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
