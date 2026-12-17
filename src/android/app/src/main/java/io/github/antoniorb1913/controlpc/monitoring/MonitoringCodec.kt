package io.github.antoniorb1913.controlpc.monitoring

import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

internal object MonitoringCodec {
    private val json =
        Json {
            encodeDefaults = true
            ignoreUnknownKeys = true
        }

    fun encode(document: MonitoringDocument): String {
        validateMonitoringDocument(document)
        return json.encodeToString(document)
    }

    fun decode(raw: String): MonitoringDocument {
        val document = json.decodeFromString<MonitoringDocument>(raw)
        validateMonitoringDocument(document)
        return document
    }
}
