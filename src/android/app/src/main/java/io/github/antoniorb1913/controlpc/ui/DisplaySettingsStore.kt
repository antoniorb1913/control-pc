package io.github.antoniorb1913.controlpc.ui

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit

internal class DisplaySettingsStore(
    context: Context,
    preferencesName: String = PREFERENCES_NAME,
) {
    private val preferences =
        context.applicationContext.getSharedPreferences(preferencesName, Context.MODE_PRIVATE)

    fun showSystemBars(): Boolean = preferences.getBoolean(KEY_SHOW_SYSTEM_BARS, false)

    fun setShowSystemBars(show: Boolean) {
        preferences.edit { putBoolean(KEY_SHOW_SYSTEM_BARS, show) }
    }

    fun keepScreenOn(): Boolean = preferences.getBoolean(KEY_KEEP_SCREEN_ON, false)

    fun setKeepScreenOn(keep: Boolean) {
        preferences.edit { putBoolean(KEY_KEEP_SCREEN_ON, keep) }
    }

    fun registerListener(listener: SharedPreferences.OnSharedPreferenceChangeListener) {
        preferences.registerOnSharedPreferenceChangeListener(listener)
    }

    fun unregisterListener(listener: SharedPreferences.OnSharedPreferenceChangeListener) {
        preferences.unregisterOnSharedPreferenceChangeListener(listener)
    }

    companion object {
        const val PREFERENCES_NAME = "controlpc_display"
        const val KEY_SHOW_SYSTEM_BARS = "show_system_bars"
        const val KEY_KEEP_SCREEN_ON = "keep_screen_on"
    }
}
