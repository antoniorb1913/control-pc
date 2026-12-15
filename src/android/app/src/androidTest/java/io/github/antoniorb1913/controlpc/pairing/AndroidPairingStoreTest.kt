package io.github.antoniorb1913.controlpc.pairing

import android.content.Context
import androidx.core.content.edit
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AndroidPairingStoreTest {
    private lateinit var context: Context
    private lateinit var store: AndroidPairingStore

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        store =
            AndroidPairingStore(
                context = context,
                preferencesName = TEST_PREFERENCES,
                cipher = AndroidKeystoreTokenCipher(TEST_KEY_ALIAS),
            )
        runBlocking { store.clear() }
    }

    @After
    fun tearDown() {
        runBlocking { store.clear() }
    }

    @Test
    fun savesAndLoadsPairing() =
        runBlocking {
            val record = testRecord()

            store.save(record)

            assertEquals(record, store.load())
        }

    @Test
    fun storesTokenEncryptedAtRest() =
        runBlocking {
            val record = testRecord()

            store.save(record)

            val preferences = context.getSharedPreferences(TEST_PREFERENCES, Context.MODE_PRIVATE)
            val storedStrings = preferences.all.values.filterIsInstance<String>()

            assertTrue(storedStrings.isNotEmpty())
            assertFalse(storedStrings.any { it.contains(record.token) })
        }

    @Test
    fun discardsPairingWhenCiphertextIsCorrupt() =
        runBlocking {
            store.save(testRecord())
            val preferences = context.getSharedPreferences(TEST_PREFERENCES, Context.MODE_PRIVATE)
            preferences.edit(commit = true) {
                putString("token_ciphertext", "no-es-una-credencial-valida")
            }

            assertNull(store.load())
            assertTrue(preferences.all.isEmpty())
        }

    @Test
    fun clearRemovesPairingAndAllowsSavingAgain() =
        runBlocking {
            store.save(testRecord())

            store.clear()

            assertNull(store.load())
            val newRecord = testRecord(deviceName = "Otro móvil de prueba")
            store.save(newRecord)
            assertEquals(newRecord, store.load())
        }

    private fun testRecord(deviceName: String = "Móvil de prueba"): PairingRecord =
        PairingRecord(
            host = "192.168.1.20",
            port = 5443,
            fingerprint = "0123456789abcdef".repeat(4),
            pcName = "Control PC",
            deviceId = "A".repeat(22),
            deviceName = deviceName,
            token = "B".repeat(43),
            permissions = setOf("monitor", "files"),
        )

    private companion object {
        const val TEST_PREFERENCES = "controlpc_pairing_test"
        const val TEST_KEY_ALIAS = "controlpc_test_device_token"
    }
}
