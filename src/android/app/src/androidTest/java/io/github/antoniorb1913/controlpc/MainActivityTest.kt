package io.github.antoniorb1913.controlpc

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MainActivityTest {
    @get:Rule
    val composeTestRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun showsMainHeader() {
        val appName = composeTestRule.activity.getString(R.string.app_name)
        val dashboardBrand =
            composeTestRule.activity.getString(R.string.dashboard_brand_prefix) +
                composeTestRule.activity.getString(R.string.dashboard_brand_suffix)
        val visibleHeader =
            if (composeTestRule.onAllNodesWithText(dashboardBrand).fetchSemanticsNodes().isNotEmpty()) {
                dashboardBrand
            } else {
                appName
            }

        composeTestRule.onNodeWithText(visibleHeader).assertIsDisplayed()
    }
}
