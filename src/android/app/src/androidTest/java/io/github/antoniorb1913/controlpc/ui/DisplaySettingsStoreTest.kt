package io.github.antoniorb1913.controlpc.ui

import android.content.Context
import androidx.core.content.edit
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DisplaySettingsStoreTest {
    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE).edit(commit = true) { clear() }
    }

    @After
    fun tearDown() {
        context.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE).edit(commit = true) { clear() }
    }

    @Test
    fun persistsWhetherSystemBarsAreAlwaysShown() {
        val store = DisplaySettingsStore(context, PREFERENCES_NAME)

        assertFalse(store.showSystemBars())
        store.setShowSystemBars(true)
        assertTrue(DisplaySettingsStore(context, PREFERENCES_NAME).showSystemBars())
        store.setShowSystemBars(false)
        assertFalse(DisplaySettingsStore(context, PREFERENCES_NAME).showSystemBars())
    }

    private companion object {
        const val PREFERENCES_NAME = "controlpc_display_test"
    }
}
