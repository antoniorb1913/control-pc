package io.github.antoniorb1913.controlpc.alerts

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AlertEventSynchronizerTest {
    @Test
    fun armsCursorWithoutDeliveringExistingEvents() =
        runBlocking {
            val store = FakeAlertWatchStore()
            val api = FakeAlertEventsApi(listOf(page(listOf(event(id = 5)), latest = 20)))
            val notifier = RecordingNotifier()
            val synchronizer = AlertEventSynchronizer(api, store, notifier)

            synchronizer.syncOnce()

            assertEquals(listOf(FetchCall(afterId = 0, limit = 1)), api.calls)
            assertTrue(notifier.events.isEmpty())
            assertEquals(AlertCursor(initialized = true, afterId = 20), store.cursor)
        }

    @Test
    fun deliversNewEventsInOrderAndAdvancesCursorAcrossPages() =
        runBlocking {
            val store = FakeAlertWatchStore(cursor = AlertCursor(initialized = true, afterId = 10))
            val api =
                FakeAlertEventsApi(
                    listOf(
                        page(listOf(event(id = 11), event(id = 12)), latest = 15),
                        page(listOf(event(id = 13)), latest = 15),
                    ),
                )
            val notifier = RecordingNotifier()
            val synchronizer = AlertEventSynchronizer(api, store, notifier, pageSize = 2)

            synchronizer.syncOnce()

            assertEquals(
                listOf(FetchCall(afterId = 10, limit = 2), FetchCall(afterId = 12, limit = 2)),
                api.calls,
            )
            assertEquals(listOf(11L, 12L, 13L), notifier.events.map { it.id })
            assertEquals(AlertCursor(initialized = true, afterId = 13), store.cursor)
        }

    @Test
    fun rebasesCursorWhenServerReportsAnOlderLatestEvent() =
        runBlocking {
            val store = FakeAlertWatchStore(cursor = AlertCursor(initialized = true, afterId = 20))
            val api = FakeAlertEventsApi(listOf(page(emptyList(), latest = 5)))
            val notifier = RecordingNotifier()
            val synchronizer = AlertEventSynchronizer(api, store, notifier)

            synchronizer.syncOnce()

            assertTrue(notifier.events.isEmpty())
            assertEquals(AlertCursor(initialized = true, afterId = 5), store.cursor)
        }

    @Test
    fun leavesCursorUnchangedWhenThereAreNoNewEvents() =
        runBlocking {
            val store = FakeAlertWatchStore(cursor = AlertCursor(initialized = true, afterId = 10))
            val api = FakeAlertEventsApi(listOf(page(emptyList(), latest = 14)))
            val notifier = RecordingNotifier()
            val synchronizer = AlertEventSynchronizer(api, store, notifier)

            synchronizer.syncOnce()

            assertTrue(notifier.events.isEmpty())
            assertEquals(AlertCursor(initialized = true, afterId = 10), store.cursor)
            assertFalse(store.cursor.afterId < 0)
        }

    @Test
    fun propagatesApiFailureWithoutAdvancingCursor() =
        runBlocking {
            val failure = AlertEventsApiException(AlertEventsFailureKind.Network)
            val store = FakeAlertWatchStore(cursor = AlertCursor(initialized = true, afterId = 10))
            val api =
                FakeAlertEventsApi(
                    responses = emptyList(),
                    failure = failure,
                )
            val notifier = RecordingNotifier()
            val synchronizer = AlertEventSynchronizer(api, store, notifier)

            try {
                synchronizer.syncOnce()
                throw AssertionError("Se esperaba el fallo de red.")
            } catch (exception: AlertEventsApiException) {
                assertEquals(AlertEventsFailureKind.Network, exception.kind)
            }

            assertTrue(notifier.events.isEmpty())
            assertEquals(AlertCursor(initialized = true, afterId = 10), store.cursor)
        }

    private fun page(
        events: List<AlertEvent>,
        latest: Long,
    ): AlertEventPage = AlertEventPage(events = events, latestEventId = latest)

    private fun event(id: Long): AlertEvent =
        AlertEvent(
            id = id,
            ruleId = "cpu-high",
            ruleName = "CPU alta",
            sensorId = "cpu-temp",
            kind = AlertEventKind.Raised,
            comparison = AlertComparison.Above,
            threshold = 80.0,
            value = 86.0,
            occurredAtUtcMillis = 1_700_000_000_000L,
            quietHours = false,
        )

    private data class FetchCall(
        val afterId: Long,
        val limit: Int,
    )

    private class FakeAlertEventsApi(
        responses: List<AlertEventPage>,
        private val failure: AlertEventsApiException? = null,
    ) : AlertEventsApi {
        private val pages = ArrayDeque(responses)
        val calls = mutableListOf<FetchCall>()

        override suspend fun fetch(
            afterId: Long,
            limit: Int,
        ): AlertEventPage {
            calls.add(FetchCall(afterId, limit))
            failure?.let { throw it }
            return pages.removeFirstOrNull() ?: error("No queda respuesta preparada.")
        }
    }

    private class FakeAlertWatchStore(
        var cursor: AlertCursor = AlertCursor(initialized = false, afterId = 0),
    ) : AlertWatchStore {
        override fun isEnabled(): Boolean = true

        override fun setEnabled(enabled: Boolean) = Unit

        override fun readCursor(): AlertCursor = cursor

        override fun saveCursor(cursor: AlertCursor) {
            this.cursor = cursor
        }

        override fun clearCursor() {
            cursor = AlertCursor(initialized = false, afterId = 0)
        }

        override fun readError(): AlertWatchError? = null

        override fun setError(error: AlertWatchError?) = Unit

        override fun observeUiChanges(onChanged: () -> Unit): AutoCloseable = AutoCloseable {}
    }

    private class RecordingNotifier : AlertEventNotifier {
        val events = mutableListOf<AlertEvent>()

        override fun deliver(event: AlertEvent) {
            events.add(event)
        }
    }
}
