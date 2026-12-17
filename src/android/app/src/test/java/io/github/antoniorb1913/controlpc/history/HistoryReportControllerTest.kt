package io.github.antoniorb1913.controlpc.history

import io.github.antoniorb1913.controlpc.pairing.PairingRecord
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.ZoneOffset

@OptIn(ExperimentalCoroutinesApi::class)
class HistoryReportControllerTest {
    @Test
    fun generatesAndSavesReportForSelectedSensorsAndRange() =
        runTest {
            val repository =
                FakeHistoryRepository().apply {
                    queryResult = mapOf(SENSOR_ID to series())
                }
            val renderer = FakeRenderer()
            val fileStore = FakeFileStore()
            val controller = controller(repository, renderer, fileStore, this)

            controller.generate(RECORD, request())
            advanceUntilIdle()

            val state = controller.state.value
            assertFalse(state.generating)
            assertNull(state.failure)
            assertEquals(
                HistoryReportResult.Saved(HistoryReportFile("Informe-ControlPC-20261217-1700.pdf", true)),
                state.result,
            )
            assertEquals(60, repository.lastResolution)
            assertEquals(NOW, repository.lastToUtcMillis)
            assertEquals(NOW - HOUR, repository.lastFromUtcMillis)
            assertEquals(listOf(SENSOR_ID), repository.lastSensors)
            assertEquals(1, renderer.reports.size)
            assertEquals(1, fileStore.savedFiles.size)
        }

    @Test
    fun reportsNoDataWithoutRendering() =
        runTest {
            val repository = FakeHistoryRepository()
            val renderer = FakeRenderer()
            val fileStore = FakeFileStore()
            val controller = controller(repository, renderer, fileStore, this)

            controller.generate(RECORD, request())
            advanceUntilIdle()

            assertEquals(HistoryReportResult.NoData, controller.state.value.result)
            assertTrue(renderer.reports.isEmpty())
            assertTrue(fileStore.savedFiles.isEmpty())
        }

    @Test
    fun mapsQueryFailureAndSkipsRendering() =
        runTest {
            val repository =
                FakeHistoryRepository().apply {
                    queryFailure = HistoryApiException(HistoryFailureKind.Network)
                }
            val renderer = FakeRenderer()
            val controller = controller(repository, renderer, FakeFileStore(), this)

            controller.generate(RECORD, request())
            advanceUntilIdle()

            assertEquals(HistoryFailureKind.Network, controller.state.value.failure)
            assertTrue(renderer.reports.isEmpty())
        }

    @Test
    fun validatesBeforeQueryingAndChecksPairing() =
        runTest {
            val repository = FakeHistoryRepository()
            val controller = controller(repository, FakeRenderer(), FakeFileStore(), this)

            controller.generate(RECORD, request().copy(sensors = emptyList()))
            advanceUntilIdle()

            assertEquals(
                HistoryReportResult.Invalid(HistoryReportValidationError.NoSensors),
                controller.state.value.result,
            )
            assertEquals(0, repository.queryCount)

            controller.generate(null, request())
            advanceUntilIdle()

            assertEquals(HistoryFailureKind.MissingPairing, controller.state.value.failure)
            assertEquals(0, repository.queryCount)
        }

    @Test
    fun reportsSaveFailureWhenRenderingFails() =
        runTest {
            val repository =
                FakeHistoryRepository().apply {
                    queryResult = mapOf(SENSOR_ID to series())
                }
            val renderer = FakeRenderer().apply { failure = IllegalStateException("sin memoria") }
            val controller = controller(repository, renderer, FakeFileStore(), this)

            controller.generate(RECORD, request())
            advanceUntilIdle()

            assertEquals(HistoryReportResult.SaveFailed, controller.state.value.result)
            assertFalse(controller.state.value.generating)
        }

    @Test
    fun usesCoarserResolutionForLongerRange() =
        runTest {
            val repository =
                FakeHistoryRepository().apply {
                    queryResult = mapOf(SENSOR_ID to series())
                }
            val controller = controller(repository, FakeRenderer(), FakeFileStore(), this)
            val request =
                request().copy(
                    fromUtcMillis = NOW - 24 * HOUR,
                    toUtcMillis = NOW,
                )

            controller.generate(RECORD, request)
            advanceUntilIdle()

            assertEquals(300, repository.lastResolution)
            assertEquals(
                24 * HOUR,
                repository.lastToUtcMillis!! - repository.lastFromUtcMillis!!,
            )
        }

    private fun controller(
        repository: HistoryRepository,
        renderer: HistoryReportRenderer,
        fileStore: HistoryReportFileStore,
        scope: kotlinx.coroutines.CoroutineScope,
    ): HistoryReportController =
        HistoryReportController(
            repository = repository,
            renderer = renderer,
            fileStore = fileStore,
            scope = scope,
            nowMillis = { NOW },
            zoneId = ZoneOffset.UTC,
        )

    private fun request(): HistoryReportRequest =
        HistoryReportRequest(
            sensors = listOf(SENSOR),
            fromUtcMillis = NOW - HOUR,
            toUtcMillis = NOW,
        )

    private fun series(): HistorySeries =
        HistorySeries(
            sensorId = SENSOR_ID,
            fromUtcMillis = NOW - HOUR,
            toUtcMillis = NOW,
            resolutionSeconds = 60,
            fetchedAtMillis = NOW,
            points =
                listOf(
                    HistoryPoint(
                        startUtcMillis = NOW - 60_000L,
                        minimum = 40.0,
                        maximum = 50.0,
                        average = 45.0,
                        sampleCount = 30,
                    ),
                ),
        )

    private class FakeHistoryRepository : HistoryRepository {
        var queryResult: Map<String, HistorySeries> = emptyMap()
        var queryFailure: Throwable? = null
        var queryCount = 0
        var lastFromUtcMillis: Long? = null
        var lastToUtcMillis: Long? = null
        var lastResolution: Int? = null
        var lastSensors: List<String> = emptyList()

        override suspend fun cached(
            range: HistoryRange,
            sensorIds: List<String>,
        ): Map<String, HistorySeries> = emptyMap()

        override suspend fun refresh(
            record: PairingRecord,
            range: HistoryRange,
            sensorIds: List<String>,
        ): HistoryRefreshResult = HistoryRefreshResult(emptyMap(), true)

        override suspend fun query(
            record: PairingRecord,
            fromUtcMillis: Long,
            toUtcMillis: Long,
            resolutionSeconds: Int,
            sensorIds: List<String>,
        ): Map<String, HistorySeries> {
            queryCount += 1
            lastFromUtcMillis = fromUtcMillis
            lastToUtcMillis = toUtcMillis
            lastResolution = resolutionSeconds
            lastSensors = sensorIds
            queryFailure?.let { failure -> throw failure }
            return queryResult
        }

        override suspend fun clear() = Unit
    }

    private class FakeRenderer : HistoryReportRenderer {
        var failure: Throwable? = null
        val reports = mutableListOf<HistoryReport>()

        override suspend fun render(report: HistoryReport): ByteArray {
            failure?.let { error -> throw error }
            reports.add(report)
            return "%PDF-1.7".toByteArray()
        }
    }

    private class FakeFileStore : HistoryReportFileStore {
        val savedFiles = mutableListOf<Pair<String, ByteArray>>()

        override suspend fun save(
            fileName: String,
            bytes: ByteArray,
        ): HistoryReportFile {
            savedFiles.add(fileName to bytes)
            return HistoryReportFile(fileName = fileName, publicDownloads = true)
        }
    }

    private companion object {
        val NOW: Long = Instant.parse("2026-12-17T17:00:00Z").toEpochMilli()
        const val HOUR = 3_600_000L
        const val SENSOR_ID = "sensor"
        val SENSOR = HistoryReportSensorInfo(SENSOR_ID, "Hardware", "Sensor", "°C")
        val RECORD =
            PairingRecord(
                host = "127.0.0.1",
                port = 54_444,
                fingerprint = "a".repeat(64),
                pcName = "PC",
                deviceId = "C".repeat(22),
                deviceName = "Móvil",
                token = "D".repeat(43),
                permissions = setOf("monitor"),
            )
    }
}
