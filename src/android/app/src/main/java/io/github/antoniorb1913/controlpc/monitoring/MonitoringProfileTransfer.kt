package io.github.antoniorb1913.controlpc.monitoring

import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.Locale

internal const val MONITORING_PROFILE_TRANSFER_FORMAT = "monitorpro.monitoring.profiles"
internal const val MONITORING_PROFILE_TRANSFER_VERSION = 1
internal const val MONITORING_PROFILE_TRANSFER_FILE_NAME = "monitorpro-perfiles.json"
internal const val MONITORING_PROFILE_TRANSFER_MIME_TYPE = "application/json"
internal const val MONITORING_PROFILE_TRANSFER_MAX_BYTES = 1_048_576

internal enum class MonitoringProfileTransferError {
    InvalidFile,
    UnsupportedVersion,
}

internal class MonitoringProfileTransferException(
    val reason: MonitoringProfileTransferError,
) : Exception()

@Serializable
internal data class MonitoringProfileTransferFile(
    val format: String,
    val version: Int,
    val profiles: List<MonitoringProfile>,
)

internal object MonitoringProfileTransferCodec {
    private val json =
        Json {
            encodeDefaults = true
            ignoreUnknownKeys = true
        }

    fun encode(profiles: List<MonitoringProfile>): String {
        validateImportedMonitoringProfiles(profiles)
        return json.encodeToString(
            MonitoringProfileTransferFile(
                format = MONITORING_PROFILE_TRANSFER_FORMAT,
                version = MONITORING_PROFILE_TRANSFER_VERSION,
                profiles = profiles,
            ),
        )
    }

    fun decode(raw: String): List<MonitoringProfile> {
        val file = decodeFile(raw)
        validateFormat(file.format)
        validateVersion(file.version)
        validateProfiles(file.profiles)
        return file.profiles
    }

    private fun decodeFile(raw: String): MonitoringProfileTransferFile =
        try {
            json.decodeFromString<MonitoringProfileTransferFile>(raw.removePrefix("\uFEFF"))
        } catch (_: SerializationException) {
            throw invalidFile()
        } catch (_: IllegalArgumentException) {
            throw invalidFile()
        }

    private fun validateFormat(format: String) {
        if (format != MONITORING_PROFILE_TRANSFER_FORMAT) {
            throw invalidFile()
        }
    }

    private fun validateVersion(version: Int) {
        if (version != MONITORING_PROFILE_TRANSFER_VERSION) {
            throw MonitoringProfileTransferException(MonitoringProfileTransferError.UnsupportedVersion)
        }
    }

    private fun validateProfiles(profiles: List<MonitoringProfile>) {
        try {
            validateImportedMonitoringProfiles(profiles)
        } catch (_: IllegalArgumentException) {
            throw invalidFile()
        }
    }

    private fun invalidFile(): MonitoringProfileTransferException =
        MonitoringProfileTransferException(MonitoringProfileTransferError.InvalidFile)
}

internal fun validateImportedMonitoringProfiles(profiles: List<MonitoringProfile>) {
    require(profiles.isNotEmpty()) {
        "El archivo no contiene perfiles de monitorización."
    }
    validateMonitoringDocument(
        MonitoringDocument(
            profiles = profiles,
            selectedProfileId = profiles.first().id,
        ),
    )
}

internal sealed interface MonitoringProfileImportResult {
    data class Imported(
        val count: Int,
    ) : MonitoringProfileImportResult

    data object LimitReached : MonitoringProfileImportResult

    data object Invalid : MonitoringProfileImportResult

    data object NotReady : MonitoringProfileImportResult
}

internal fun mergeImportedMonitoringProfiles(
    current: MonitoringDocument,
    imported: List<MonitoringProfile>,
    newId: () -> String,
): MonitoringDocument? {
    if (current.profiles.size + imported.size > MONITORING_MAX_PROFILES) {
        return null
    }

    val existingIds = current.profiles.mapTo(mutableSetOf()) { it.id }
    val takenNames = current.profiles.mapTo(mutableSetOf()) { it.name.trim().lowercase(Locale.ROOT) }
    val added =
        imported.map { profile ->
            val newProfileId = generateUniqueMonitoringId(existingIds, newId)
            existingIds += newProfileId
            profile.copy(
                id = newProfileId,
                name = uniqueImportedProfileName(profile.name, takenNames),
            )
        }

    return current.copy(profiles = current.profiles + added)
}

private fun uniqueImportedProfileName(
    requested: String,
    taken: MutableSet<String>,
): String {
    val base = requested.trim()
    var candidate = base
    var suffix = 2

    while (!taken.add(candidate.lowercase(Locale.ROOT))) {
        val suffixText = " ($suffix)"
        val maxBaseLength = (MONITORING_MAX_PROFILE_NAME_LENGTH - suffixText.length).coerceAtLeast(1)
        candidate = base.take(maxBaseLength).trimEnd() + suffixText
        suffix += 1
    }

    return candidate
}
