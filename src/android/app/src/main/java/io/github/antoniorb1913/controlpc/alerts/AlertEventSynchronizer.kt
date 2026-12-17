package io.github.antoniorb1913.controlpc.alerts

internal fun interface AlertEventNotifier {
    fun deliver(event: AlertEvent)
}

internal class AlertEventSynchronizer(
    private val api: AlertEventsApi,
    private val store: AlertWatchStore,
    private val notifier: AlertEventNotifier,
    private val pageSize: Int = ALERT_EVENTS_MAX_PAGE_SIZE,
) {
    init {
        require(pageSize in 1..ALERT_EVENTS_MAX_PAGE_SIZE) { "El tamaño de página de alertas no es válido." }
    }

    suspend fun syncOnce() {
        val cursor = store.readCursor()

        if (cursor.initialized) {
            syncFrom(cursor.afterId)
        } else {
            armCursor()
        }
    }

    private suspend fun syncFrom(startAfterId: Long) {
        var afterId = startAfterId

        while (true) {
            val page = api.fetch(afterId, pageSize)

            if (page.events.isEmpty() && page.latestEventId < afterId) {
                store.saveCursor(AlertCursor(initialized = true, afterId = page.latestEventId))
                return
            }

            page.events.forEach(notifier::deliver)
            val lastId = page.events.lastOrNull()?.id

            if (lastId != null) {
                store.saveCursor(AlertCursor(initialized = true, afterId = lastId))
                afterId = lastId
            }

            if (page.events.size < pageSize) {
                return
            }
        }
    }

    private suspend fun armCursor() {
        val page = api.fetch(0, 1)
        store.saveCursor(AlertCursor(initialized = true, afterId = page.latestEventId))
    }
}
