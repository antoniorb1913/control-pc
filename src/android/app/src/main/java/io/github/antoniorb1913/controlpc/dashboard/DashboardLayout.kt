package io.github.antoniorb1913.controlpc.dashboard

import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.Locale

@Serializable
internal enum class DashboardCardType {
    Group,
    Volume,
}

@Serializable
internal data class DashboardCard(
    val type: DashboardCardType,
    val reference: String,
    val wide: Boolean = false,
) {
    val stableKey: String
        get() = "${type.name}:$reference"
}

internal data class DashboardLayout(
    val cards: List<DashboardCard> = emptyList(),
) {
    fun contains(
        type: DashboardCardType,
        reference: String,
    ): Boolean = cards.any { it.type == type && it.reference == reference }

    fun add(card: DashboardCard): DashboardLayout {
        val valid = card.reference.isNotBlank() && card.reference.length <= DASHBOARD_MAX_REFERENCE_LENGTH
        if (!valid || cards.size >= DASHBOARD_MAX_CARDS || contains(card.type, card.reference)) {
            return this
        }

        return copy(cards = cards + card)
    }

    fun remove(
        type: DashboardCardType,
        reference: String,
    ): DashboardLayout =
        copy(
            cards =
                cards.filterNot { card ->
                    card.type == type && card.reference == reference
                },
        )

    fun toggleSize(
        type: DashboardCardType,
        reference: String,
    ): DashboardLayout =
        copy(
            cards =
                cards.map { card ->
                    if (card.type == type && card.reference == reference) {
                        card.copy(wide = !card.wide)
                    } else {
                        card
                    }
                },
        )

    fun move(
        type: DashboardCardType,
        reference: String,
        delta: Int,
    ): DashboardLayout {
        val index = cards.indexOfFirst { it.type == type && it.reference == reference }
        val target = index + delta
        if (index < 0 || target !in cards.indices) {
            return this
        }

        val reordered = cards.toMutableList()
        val card = reordered.removeAt(index)
        reordered.add(target, card)
        return copy(cards = reordered)
    }
}

internal fun resolveDashboardLayout(
    custom: DashboardLayout?,
    groups: List<DashboardGroup>,
    volumes: List<DashboardVolume>,
): DashboardLayout = custom ?: defaultDashboardLayout(groups, volumes)

internal fun defaultDashboardLayout(
    groups: List<DashboardGroup>,
    volumes: List<DashboardVolume>,
): DashboardLayout {
    val availableGroups = groups.filter { it.metrics.isNotEmpty() }
    val preferredGroups = availableGroups.filter { isDefaultDashboardGroup(it.id) }
    val selectedGroups = preferredGroups.ifEmpty { availableGroups }
    val cards =
        buildList {
            selectedGroups.forEach { group ->
                add(DashboardCard(type = DashboardCardType.Group, reference = group.id))
            }
            volumes.forEach { volume ->
                add(
                    DashboardCard(
                        type = DashboardCardType.Volume,
                        reference = volume.id,
                        wide = true,
                    ),
                )
            }
        }

    return DashboardLayout(cards.take(DASHBOARD_MAX_CARDS))
}

internal object DashboardLayoutCodec {
    fun encode(layout: DashboardLayout): String =
        json.encodeToString(
            StoredDashboardLayout(
                version = VERSION,
                cards = layout.cards,
            ),
        )

    fun decode(raw: String): DashboardLayout {
        val stored = json.decodeFromString<StoredDashboardLayout>(raw)
        require(stored.version == VERSION) { "La versión de la personalización no es compatible." }
        require(stored.cards.size <= DASHBOARD_MAX_CARDS) { "La personalización tiene demasiadas tarjetas." }

        val seen = mutableSetOf<Pair<DashboardCardType, String>>()
        stored.cards.forEach { card ->
            require(card.reference.isNotBlank()) { "La personalización contiene una tarjeta vacía." }
            require(card.reference.length <= DASHBOARD_MAX_REFERENCE_LENGTH) {
                "La personalización contiene una referencia demasiado larga."
            }
            require(seen.add(card.type to card.reference)) { "La personalización contiene tarjetas duplicadas." }
        }

        return DashboardLayout(stored.cards)
    }

    private val json =
        Json {
            encodeDefaults = true
            ignoreUnknownKeys = true
        }

    @Serializable
    private data class StoredDashboardLayout(
        val version: Int,
        val cards: List<DashboardCard>,
    )

    private const val VERSION = 1
}

internal const val DASHBOARD_MAX_CARDS = 64
internal const val DASHBOARD_MAX_REFERENCE_LENGTH = 200

private fun isDefaultDashboardGroup(groupId: String): Boolean {
    val normalized = groupId.lowercase(Locale.ROOT)
    return normalized == "cpu" ||
        normalized == "memory" ||
        normalized.startsWith("gpu")
}
