package io.github.antoniorb1913.controlpc

import android.content.SharedPreferences
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import android.view.accessibility.AccessibilityManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import io.github.antoniorb1913.controlpc.ui.ControlPcApp
import io.github.antoniorb1913.controlpc.ui.DisplaySettingsStore
import io.github.antoniorb1913.controlpc.ui.shouldShowSystemBars
import io.github.antoniorb1913.controlpc.ui.theme.ControlPcTheme

class MainActivity : ComponentActivity() {
    private val displaySettings by lazy { DisplaySettingsStore(applicationContext) }
    private val accessibilityManager by lazy { getSystemService(AccessibilityManager::class.java) }
    private val displaySettingsListener =
        SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            when (key) {
                DisplaySettingsStore.KEY_SHOW_SYSTEM_BARS -> refreshSystemBars()
                DisplaySettingsStore.KEY_KEEP_SCREEN_ON -> refreshKeepScreenOn()
            }
        }
    private val accessibilityStateListener =
        AccessibilityManager.AccessibilityStateChangeListener {
            refreshSystemBars()
        }
    private val touchExplorationListener =
        AccessibilityManager.TouchExplorationStateChangeListener {
            refreshSystemBars()
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureFullScreen()
        applyKeepScreenOnSetting()
        registerSystemBarsListeners()
        setContent {
            ControlPcTheme {
                ControlPcApp()
            }
        }
    }

    override fun onResume() {
        super.onResume()
        refreshSystemBars()
        applyKeepScreenOnSetting()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            refreshSystemBars()
        }
    }

    override fun onDestroy() {
        unregisterSystemBarsListeners()
        super.onDestroy()
    }

    private fun configureFullScreen() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            window.attributes =
                window.attributes.apply {
                    layoutInDisplayCutoutMode =
                        WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                }
        }
        applySystemBarsVisibility()
    }

    private fun registerSystemBarsListeners() {
        displaySettings.registerListener(displaySettingsListener)
        accessibilityManager.addAccessibilityStateChangeListener(accessibilityStateListener)
        accessibilityManager.addTouchExplorationStateChangeListener(touchExplorationListener)
    }

    private fun unregisterSystemBarsListeners() {
        displaySettings.unregisterListener(displaySettingsListener)
        accessibilityManager.removeAccessibilityStateChangeListener(accessibilityStateListener)
        accessibilityManager.removeTouchExplorationStateChangeListener(touchExplorationListener)
    }

    private fun refreshSystemBars() {
        runOnUiThread { applySystemBarsVisibility() }
    }

    private fun refreshKeepScreenOn() {
        runOnUiThread { applyKeepScreenOnSetting() }
    }

    private fun applyKeepScreenOnSetting() {
        if (displaySettings.keepScreenOn()) {
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    private fun applySystemBarsVisibility() {
        WindowCompat.getInsetsController(window, window.decorView).apply {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            isAppearanceLightStatusBars = false
            isAppearanceLightNavigationBars = false
            if (
                shouldShowSystemBars(
                    showSystemBars = displaySettings.showSystemBars(),
                    accessibilityEnabled = accessibilityManager.isEnabled,
                    touchExplorationEnabled = accessibilityManager.isTouchExplorationEnabled,
                )
            ) {
                show(WindowInsetsCompat.Type.systemBars())
            } else {
                hide(WindowInsetsCompat.Type.systemBars())
            }
        }
    }
}
