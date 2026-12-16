package io.github.antoniorb1913.controlpc.dashboard

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.IOException

@RunWith(AndroidJUnit4::class)
class AndroidDashboardLayoutStoreTest {
    private lateinit var context: Context
    private lateinit var store: AndroidDashboardLayoutStore

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        preferences().edit().clear().commit()
        store = AndroidDashboardLayoutStore(context, preferencesName = TEST_PREFERENCES)
    }

    @After
    fun tearDown() {
        preferences().edit().clear().commit()
    }

    @Test
    fun returnsNullWhenThereIsNoSavedLayout() =
        runBlocking {
            assertNull(store.load())
        }

    @Test
    fun savesAndLoadsLayout() =
        runBlocking {
            val layout =
                DashboardLayout(
                    listOf(
                        DashboardCard(DashboardCardType.Group, "cpu"),
                        DashboardCard(DashboardCardType.Volume, "volume:C:", wide = true),
                    ),
                )

            store.save(layout)

            assertEquals(layout, store.load())
        }

    @Test
    fun discardsCorruptLayout() =
        runBlocking {
            preferences().edit().putString("layout", "no es json").commit()
            var failed = false

            try {
                store.load()
            } catch (_: IOException) {
                failed = true
            }

            assertTrue(failed)
            assertNull(preferences().getString("layout", null))
        }

    private fun preferences() = context.getSharedPreferences(TEST_PREFERENCES, Context.MODE_PRIVATE)

    private companion object {
        const val TEST_PREFERENCES = "controlpc_dashboard_test"
    }
}
