package io.github.antoniorb1913.controlpc.alerts

import android.content.Context
import androidx.core.content.edit
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AndroidAlertWatchStoreTest {
    private lateinit var context: Context
    private lateinit var store: AndroidAlertWatchStore

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE).edit(commit = true) { clear() }
        store = AndroidAlertWatchStore(context, PREFERENCES_NAME)
    }

    @After
    fun tearDown() {
        context.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE).edit(commit = true) { clear() }
    }

    @Test
    fun persistsEnabledCursorAndError() {
        assertFalse(store.isEnabled())
        assertEquals(AlertCursor(initialized = false, afterId = 0), store.readCursor())

        store.setEnabled(true)
        store.saveCursor(AlertCursor(initialized = true, afterId = 42))
        store.setError(AlertWatchError.Forbidden)

        val reopened = AndroidAlertWatchStore(context, PREFERENCES_NAME)
        assertTrue(reopened.isEnabled())
        assertEquals(AlertCursor(initialized = true, afterId = 42), reopened.readCursor())
        assertEquals(AlertWatchError.Forbidden, reopened.readError())

        reopened.clearCursor()
        reopened.setError(null)
        reopened.setEnabled(false)

        assertFalse(reopened.isEnabled())
        assertEquals(AlertCursor(initialized = false, afterId = 0), reopened.readCursor())
        assertNull(reopened.readError())
    }

    private companion object {
        const val PREFERENCES_NAME = "controlpc_alert_watch_test"
    }
}
