package io.github.antoniorb1913.controlpc.ui

import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.antoniorb1913.controlpc.dashboard.DashboardCard
import io.github.antoniorb1913.controlpc.dashboard.DashboardCardType
import io.github.antoniorb1913.controlpc.dashboard.DashboardGroup
import io.github.antoniorb1913.controlpc.dashboard.DashboardLayout
import io.github.antoniorb1913.controlpc.dashboard.DashboardLayoutAction
import io.github.antoniorb1913.controlpc.ui.theme.ControlPcTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DashboardEditorScreenTest {
    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun reordersResizesAndRemovesCards() {
        val first = DashboardCard(DashboardCardType.Group, "cpu")
        val second = DashboardCard(DashboardCardType.Volume, "volume:C:", wide = true)
        val actions = mutableListOf<DashboardLayoutAction>()
        val state =
            ControlPcUiState(
                loaded = true,
                dashboardLayoutLoaded = true,
                dashboardLayout = DashboardLayout(listOf(first, second)),
            )

        setEditorContent(state = state, onAction = { action -> actions.add(action) })

        composeTestRule.onAllNodesWithText("Bajar")[0].performClick()
        composeTestRule.onAllNodesWithText("Ampliar")[0].performClick()
        composeTestRule.onAllNodesWithText("Quitar")[0].performClick()

        composeTestRule.runOnIdle {
            assertEquals(
                listOf(
                    DashboardLayoutAction.Move(first, 1),
                    DashboardLayoutAction.Resize(first),
                    DashboardLayoutAction.Remove(first),
                ),
                actions,
            )
        }
    }

    @Test
    fun addsAvailableGroupFromDialog() {
        val actions = mutableListOf<DashboardLayoutAction>()
        val state =
            ControlPcUiState(
                loaded = true,
                dashboardLayoutLoaded = true,
                dashboardLayout = DashboardLayout(),
                dashboardGroups = listOf(DashboardGroup(id = "cpu", metrics = emptyList())),
            )

        setEditorContent(state = state, onAction = { action -> actions.add(action) })

        composeTestRule.onNodeWithText("Añadir tarjeta").performClick()
        composeTestRule.onNodeWithText("Añadir").performClick()

        composeTestRule.runOnIdle {
            assertEquals(
                listOf(DashboardLayoutAction.Add(DashboardCardType.Group, "cpu")),
                actions,
            )
        }
    }

    private fun setEditorContent(
        state: ControlPcUiState,
        onAction: (DashboardLayoutAction) -> Unit = {},
    ) {
        composeTestRule.setContent {
            ControlPcTheme {
                DashboardEditorScreen(
                    state = state,
                    onBack = {},
                    onAction = onAction,
                    onDismissMessage = {},
                )
            }
        }
    }
}
