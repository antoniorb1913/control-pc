package io.github.antoniorb1913.controlpc.pairing

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.core.content.edit
import io.github.antoniorb1913.controlpc.AppContract
import io.github.antoniorb1913.controlpc.network.isBase64UrlOfLength
import io.github.antoniorb1913.controlpc.network.isPrivateIpv4
import io.github.antoniorb1913.controlpc.network.isValidPort
import io.github.antoniorb1913.controlpc.network.normalizeFingerprint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import java.security.GeneralSecurityException
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

internal interface PairingStore {
    suspend fun load(): PairingRecord?

    suspend fun save(record: PairingRecord)

    suspend fun clear()
}

private data class StoredPairing(
    val host: String,
    val port: Int,
    val fingerprint: String,
    val pcName: String,
    val deviceId: String,
    val deviceName: String,
    val permissions: String,
    val iv: String,
    val ciphertext: String,
)

internal class AndroidPairingStore(
    context: Context,
    preferencesName: String = PREFERENCES_NAME,
    private val cipher: AndroidKeystoreTokenCipher = AndroidKeystoreTokenCipher(),
) : PairingStore {
    private val preferences =
        context.applicationContext.getSharedPreferences(
            preferencesName,
            Context.MODE_PRIVATE,
        )

    override suspend fun load(): PairingRecord? =
        withContext(Dispatchers.IO) {
            val stored = readStored() ?: return@withContext null

            buildRecord(stored) ?: run {
                clearCorruptData()
                return@withContext null
            }
        }

    override suspend fun save(record: PairingRecord) =
        withContext(Dispatchers.IO) {
            val encrypted =
                try {
                    cipher.encrypt(record.token)
                } catch (exception: GeneralSecurityException) {
                    throw IOException("No se pudo cifrar el token del dispositivo.", exception)
                }
            val saved =
                preferences
                    .edit()
                    .putString(KEY_HOST, record.host)
                    .putInt(KEY_PORT, record.port)
                    .putString(KEY_FINGERPRINT, record.fingerprint)
                    .putString(KEY_PC_NAME, record.pcName)
                    .putString(KEY_DEVICE_ID, record.deviceId)
                    .putString(KEY_DEVICE_NAME, record.deviceName)
                    .putString(KEY_PERMISSIONS, record.permissions.sorted().joinToString(PERMISSION_SEPARATOR))
                    .putString(KEY_TOKEN_IV, encrypted.iv)
                    .putString(KEY_TOKEN_CIPHERTEXT, encrypted.ciphertext)
                    .commit()

            if (!saved) {
                throw IOException("No se pudo guardar el emparejamiento.")
            }
        }

    override suspend fun clear() =
        withContext(Dispatchers.IO) {
            val cleared = preferences.edit().clear().commit()
            cipher.deleteKey()

            if (!cleared) {
                throw IOException("No se pudo borrar el emparejamiento.")
            }
        }

    private fun readStored(): StoredPairing? {
        val values = STRING_KEYS.associateWith { preferences.getString(it, null) }

        if (values.values.any { it == null }) {
            return null
        }

        return StoredPairing(
            host = values.getValue(KEY_HOST)!!,
            port = preferences.getInt(KEY_PORT, 0),
            fingerprint = values.getValue(KEY_FINGERPRINT)!!,
            pcName = values.getValue(KEY_PC_NAME)!!,
            deviceId = values.getValue(KEY_DEVICE_ID)!!,
            deviceName = values.getValue(KEY_DEVICE_NAME)!!,
            permissions = values.getValue(KEY_PERMISSIONS)!!,
            iv = values.getValue(KEY_TOKEN_IV)!!,
            ciphertext = values.getValue(KEY_TOKEN_CIPHERTEXT)!!,
        )
    }

    private fun buildRecord(stored: StoredPairing): PairingRecord? {
        val fingerprint = normalizeFingerprint(stored.fingerprint)
        val pcName = DeviceNameValidator.normalize(stored.pcName)
        val deviceName = DeviceNameValidator.normalize(stored.deviceName)
        val token = decryptToken(stored)
        val permissions =
            stored.permissions
                .split(PERMISSION_SEPARATOR)
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .toSet()
        val validHost = isPrivateIpv4(stored.host) && isValidPort(stored.port)
        val validIdentity = fingerprint != null && pcName != null && deviceName != null
        val validDevice =
            isBase64UrlOfLength(stored.deviceId, AppContract.DEVICE_ID_LENGTH) &&
                token != null &&
                isBase64UrlOfLength(token, AppContract.TOKEN_LENGTH) &&
                permissions.isNotEmpty()

        if (!validHost || !validIdentity || !validDevice) {
            return null
        }

        return PairingRecord(
            host = stored.host,
            port = stored.port,
            fingerprint = fingerprint,
            pcName = pcName,
            deviceId = stored.deviceId,
            deviceName = deviceName,
            token = token,
            permissions = permissions,
        )
    }

    private fun decryptToken(stored: StoredPairing): String? =
        try {
            cipher.decrypt(stored.iv, stored.ciphertext)
        } catch (_: GeneralSecurityException) {
            null
        } catch (_: IllegalArgumentException) {
            null
        }

    private fun clearCorruptData() {
        preferences.edit(commit = true) { clear() }
        cipher.deleteKey()
    }

    private companion object {
        const val PREFERENCES_NAME = "controlpc_pairing"
        const val PERMISSION_SEPARATOR = ","
        const val KEY_HOST = "host"
        const val KEY_PORT = "port"
        const val KEY_FINGERPRINT = "fingerprint"
        const val KEY_PC_NAME = "pc_name"
        const val KEY_DEVICE_ID = "device_id"
        const val KEY_DEVICE_NAME = "device_name"
        const val KEY_PERMISSIONS = "permissions"
        const val KEY_TOKEN_IV = "token_iv"
        const val KEY_TOKEN_CIPHERTEXT = "token_ciphertext"
        val STRING_KEYS =
            listOf(
                KEY_HOST,
                KEY_FINGERPRINT,
                KEY_PC_NAME,
                KEY_DEVICE_ID,
                KEY_DEVICE_NAME,
                KEY_PERMISSIONS,
                KEY_TOKEN_IV,
                KEY_TOKEN_CIPHERTEXT,
            )
    }
}

internal data class EncryptedToken(
    val iv: String,
    val ciphertext: String,
)

internal class AndroidKeystoreTokenCipher(
    private val keyAlias: String = DEFAULT_KEY_ALIAS,
) {
    fun encrypt(plainText: String): EncryptedToken {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        val ciphertext = cipher.doFinal(plainText.toByteArray(Charsets.UTF_8))

        return EncryptedToken(
            iv = Base64.encodeToString(cipher.iv, Base64.NO_WRAP),
            ciphertext = Base64.encodeToString(ciphertext, Base64.NO_WRAP),
        )
    }

    fun decrypt(
        ivBase64: String,
        ciphertextBase64: String,
    ): String {
        val iv = Base64.decode(ivBase64, Base64.NO_WRAP)
        val ciphertext = Base64.decode(ciphertextBase64, Base64.NO_WRAP)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(
            Cipher.DECRYPT_MODE,
            getOrCreateKey(),
            GCMParameterSpec(GCM_TAG_BITS, iv),
        )
        val plaintext = cipher.doFinal(ciphertext)
        return String(plaintext, Charsets.UTF_8)
    }

    fun deleteKey() {
        val keyStore = keyStore()
        if (keyStore.containsAlias(keyAlias)) {
            keyStore.deleteEntry(keyAlias)
        }
    }

    private fun getOrCreateKey(): SecretKey {
        val keyStore = keyStore()
        val existing = keyStore.getKey(keyAlias, null) as? SecretKey

        if (existing != null) {
            return existing
        }

        val generator =
            KeyGenerator.getInstance(
                KeyProperties.KEY_ALGORITHM_AES,
                ANDROID_KEYSTORE,
            )
        val spec =
            KeyGenParameterSpec
                .Builder(
                    keyAlias,
                    KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
                ).setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(KEY_SIZE_BITS)
                .setRandomizedEncryptionRequired(true)
                .build()
        generator.init(spec)
        return generator.generateKey()
    }

    private fun keyStore(): KeyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }

    private companion object {
        const val ANDROID_KEYSTORE = "AndroidKeyStore"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val KEY_SIZE_BITS = 256
        const val GCM_TAG_BITS = 128
    }
}

private const val DEFAULT_KEY_ALIAS = "controlpc_device_token"
