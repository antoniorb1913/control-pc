package io.github.antoniorb1913.controlpc.ui

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SystemBarsPolicyTest {
    @Test
    fun keepsImmersiveModeByDefault() {
        assertFalse(
            shouldShowSystemBars(
                showSystemBars = false,
                accessibilityEnabled = false,
                touchExplorationEnabled = false,
            ),
        )
    }

    @Test
    fun showsBarsWhenTheUserRequestsThem() {
        assertTrue(
            shouldShowSystemBars(
                showSystemBars = true,
                accessibilityEnabled = false,
                touchExplorationEnabled = false,
            ),
        )
    }

    @Test
    fun showsBarsWhenAccessibilityIsEnabled() {
        assertTrue(
            shouldShowSystemBars(
                showSystemBars = false,
                accessibilityEnabled = true,
                touchExplorationEnabled = false,
            ),
        )
    }

    @Test
    fun showsBarsWithTouchExploration() {
        assertTrue(
            shouldShowSystemBars(
                showSystemBars = false,
                accessibilityEnabled = false,
                touchExplorationEnabled = true,
            ),
        )
    }
}
