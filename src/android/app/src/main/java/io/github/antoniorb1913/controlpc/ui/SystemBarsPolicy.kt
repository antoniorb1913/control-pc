package io.github.antoniorb1913.controlpc.ui

internal fun shouldShowSystemBars(
    showSystemBars: Boolean,
    accessibilityEnabled: Boolean,
    touchExplorationEnabled: Boolean,
): Boolean = showSystemBars || accessibilityEnabled || touchExplorationEnabled
