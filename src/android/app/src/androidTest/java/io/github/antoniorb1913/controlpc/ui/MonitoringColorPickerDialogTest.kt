package io.github.antoniorb1913.controlpc.ui

import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertRangeInfoEquals
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.antoniorb1913.controlpc.ui.theme.ControlPcTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MonitoringColorPickerDialogTest {
    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun colorSlidersMoveWhenValueChanges() {
        composeTestRule.setContent {
            ControlPcTheme {
                MonitoringColorPickerDialog(
                    initialColorArgb = 0xFF000000L,
                    onAccept = {},
                    onDismiss = {},
                )
            }
        }

        composeTestRule
            .onNodeWithTag("monitoring-color-hue")
            .assertRangeInfoEquals(ProgressBarRangeInfo(0f, 0f..360f))
        composeTestRule
            .onNodeWithTag("monitoring-color-hue")
            .performSemanticsAction(SemanticsActions.SetProgress) { setProgress ->
                assertTrue(setProgress(120f))
            }
        composeTestRule
            .onNodeWithTag("monitoring-color-hue")
            .assertRangeInfoEquals(ProgressBarRangeInfo(120f, 0f..360f))
        composeTestRule.onNodeWithText("120°").assertIsDisplayed()

        composeTestRule
            .onNodeWithTag("monitoring-color-saturation")
            .performSemanticsAction(SemanticsActions.SetProgress) { setProgress ->
                assertTrue(setProgress(0.5f))
            }
        composeTestRule
            .onNodeWithTag("monitoring-color-saturation")
            .assertRangeInfoEquals(ProgressBarRangeInfo(0.5f, 0f..1f))
        composeTestRule.onNodeWithText("50 %").assertIsDisplayed()

        composeTestRule
            .onNodeWithTag("monitoring-color-value")
            .performSemanticsAction(SemanticsActions.SetProgress) { setProgress ->
                assertTrue(setProgress(0.75f))
            }
        composeTestRule
            .onNodeWithTag("monitoring-color-value")
            .assertRangeInfoEquals(ProgressBarRangeInfo(0.75f, 0f..1f))
        composeTestRule.onNodeWithText("75 %").assertIsDisplayed()
    }
}
