package io.github.antoniorb1913.controlpc.cleanup

import io.github.antoniorb1913.controlpc.pairing.PairingRecord
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class CleanupControllerTest {
    @Test
    fun loadsPreviewAndOnlyTogglesSelectableCategories() =
        runTest {
            val api = FakeCleanupApi()
            val controller = cleanupController(api)
            controller.setPairing(testPairing())

            controller.handle(CleanupAction.Refresh)
            advanceUntilIdle()

            val loaded = controller.state.value
            assertTrue(loaded.loaded)
            assertNotNull(loaded.preview)
            assertEquals(1, api.previewCalls)

            controller.handle(CleanupAction.ToggleCategory("downloads"))
            controller.handle(CleanupAction.ToggleCategory("user_temp"))
            controller.handle(CleanupAction.ToggleCategory("windows_temp"))
            controller.handle(CleanupAction.ToggleCategory("no_existe"))

            assertEquals(setOf("downloads"), controller.state.value.selectedIds)
            assertEquals(1, controller.state.value.selectedCount)
            assertTrue(controller.state.value.canExecute)

            controller.handle(CleanupAction.ToggleCategory("downloads"))
            assertTrue(
                controller.state.value.selectedIds
                    .isEmpty(),
            )
            assertFalse(controller.state.value.canExecute)
        }

    @Test
    fun executesSelectionRefreshesPreviewAndKeepsResult() =
        runTest {
            val api = FakeCleanupApi()
            val controller = cleanupController(api)
            controller.setPairing(testPairing())
            controller.handle(CleanupAction.Refresh)
            advanceUntilIdle()
            controller.handle(CleanupAction.ToggleCategory("downloads"))

            controller.handle(CleanupAction.Execute)
            advanceUntilIdle()

            val state = controller.state.value
            assertEquals(1, api.executeCalls)
            assertEquals("token-1", api.lastToken)
            assertEquals(listOf("downloads"), api.lastCategoryIds)
            assertNotNull(state.executionResult)
            assertTrue(state.executionResult?.failedCategories?.isEmpty() == true)
            assertTrue(state.selectedIds.isEmpty())
            assertFalse(state.executing)
            assertEquals(2, api.previewCalls)

            controller.handle(CleanupAction.DismissExecutionResult)
            assertNull(controller.state.value.executionResult)
        }

    @Test
    fun requiresCleanupPermissionAndDoesNotCallTheApi() =
        runTest {
            val api = FakeCleanupApi()
            val controller = cleanupController(api)
            controller.setPairing(testPairing(permissions = setOf("monitor", "files")))

            controller.handle(CleanupAction.Refresh)
            advanceUntilIdle()

            val state = controller.state.value
            assertFalse(state.hasCleanupPermission)
            assertTrue(state.permissionMissing)
            assertEquals(0, api.previewCalls)
            assertNull(state.preview)
        }

    @Test
    fun waitsForNetworkPermissionBeforeCallingTheApi() =
        runTest {
            val api = FakeCleanupApi()
            val controller = cleanupController(api)
            controller.setPairing(testPairing())
            controller.setNetworkAvailable(false)

            controller.handle(CleanupAction.Refresh)
            advanceUntilIdle()

            assertEquals(0, api.previewCalls)
            assertFalse(controller.state.value.networkAvailable)

            controller.setNetworkAvailable(true)
            controller.handle(CleanupAction.Refresh)
            advanceUntilIdle()

            assertEquals(1, api.previewCalls)
            assertTrue(controller.state.value.loaded)
        }

    @Test
    fun executionFailureKeepsPreviewAndReportsTheFailure() =
        runTest {
            val api = FakeCleanupApi()
            val controller = cleanupController(api)
            controller.setPairing(testPairing())
            controller.handle(CleanupAction.Refresh)
            advanceUntilIdle()
            controller.handle(CleanupAction.ToggleCategory("downloads"))
            api.executeFailure = CleanupFailure(CleanupFailureKind.PreviewExpired)

            controller.handle(CleanupAction.Execute)
            advanceUntilIdle()

            val state = controller.state.value
            assertFalse(state.executing)
            assertNull(state.executionResult)
            assertEquals(CleanupFailureKind.PreviewExpired, state.executionError?.kind)
            assertNotNull(state.preview)
            assertEquals(setOf("downloads"), state.selectedIds)
        }

    @Test
    fun refreshFailureClearsThePreviousPreview() =
        runTest {
            val api = FakeCleanupApi()
            val controller = cleanupController(api)
            controller.setPairing(testPairing())
            controller.handle(CleanupAction.Refresh)
            advanceUntilIdle()
            api.previewFailure = CleanupFailure(CleanupFailureKind.Network)

            controller.handle(CleanupAction.Refresh)
            advanceUntilIdle()

            val state = controller.state.value
            assertNull(state.preview)
            assertFalse(state.loaded)
            assertFalse(state.loading)
            assertEquals(CleanupFailureKind.Network, state.error?.kind)
        }

    @Test
    fun newPairingResetsThePreviousCleanupState() =
        runTest {
            val api = FakeCleanupApi()
            val controller = cleanupController(api)
            controller.setPairing(testPairing())
            controller.handle(CleanupAction.Refresh)
            advanceUntilIdle()
            controller.handle(CleanupAction.ToggleCategory("downloads"))

            controller.setPairing(testPairing(deviceId = "device-2", permissions = emptySet()))

            val state = controller.state.value
            assertNull(state.preview)
            assertTrue(state.selectedIds.isEmpty())
            assertFalse(state.loaded)
            assertFalse(state.hasCleanupPermission)
            assertTrue(state.permissionMissing)
        }

    private fun TestScope.cleanupController(api: FakeCleanupApi): CleanupController =
        CleanupController(
            scope = this,
            apiFactory = { api },
            ioDispatcher = StandardTestDispatcher(testScheduler),
        )

    private fun testPairing(
        deviceId: String = "device-1",
        permissions: Set<String> = setOf("monitor", "files", "cleanup"),
    ): PairingRecord =
        PairingRecord(
            host = "127.0.0.1",
            port = 54444,
            fingerprint = "a".repeat(64),
            pcName = "Control PC",
            deviceId = deviceId,
            deviceName = "Móvil de pruebas",
            token = "token-de-prueba",
            permissions = permissions,
        )

    private class FakeCleanupApi : CleanupApi {
        var previewResult: CleanupPreview = cleanupPreview()
        var previewFailure: CleanupFailure? = null
        var executeResult: CleanupExecutionResult = cleanupResult()
        var executeFailure: CleanupFailure? = null
        var previewCalls: Int = 0
            private set
        var executeCalls: Int = 0
            private set
        var lastToken: String? = null
            private set
        var lastCategoryIds: List<String> = emptyList()
            private set

        override suspend fun preview(): CleanupPreview {
            previewCalls += 1
            previewFailure?.let { failure -> throw CleanupApiException(failure) }
            return previewResult
        }

        override suspend fun execute(
            confirmationToken: String,
            categoryIds: List<String>,
        ): CleanupExecutionResult {
            executeCalls += 1
            lastToken = confirmationToken
            lastCategoryIds = categoryIds
            executeFailure?.let { failure -> throw CleanupApiException(failure) }
            return executeResult
        }
    }

    private companion object {
        fun cleanupPreview(): CleanupPreview =
            CleanupPreview(
                confirmationToken = "token-1",
                expiresAtUtcMillis = 1_800_000_000_000L,
                categories =
                    listOf(
                        CleanupCategory(
                            id = "recycle_bin",
                            name = "Papelera de reciclaje",
                            available = true,
                            files = 2,
                            bytes = 2048,
                            unavailableReason = null,
                        ),
                        CleanupCategory(
                            id = "downloads",
                            name = "Descargas",
                            available = true,
                            files = 1,
                            bytes = 12,
                            unavailableReason = null,
                        ),
                        CleanupCategory(
                            id = "user_temp",
                            name = "Temporales del usuario",
                            available = true,
                            files = 0,
                            bytes = 0,
                            unavailableReason = null,
                        ),
                        CleanupCategory(
                            id = "windows_temp",
                            name = "Temporales de Windows",
                            available = false,
                            files = 0,
                            bytes = 0,
                            unavailableReason = "El ayudante de limpieza no está disponible.",
                        ),
                    ),
            )

        fun cleanupResult(): CleanupExecutionResult =
            CleanupExecutionResult(
                completedAtUtcMillis = 1_800_000_010_000L,
                categories =
                    listOf(
                        CleanupCategoryOutcome(
                            id = "downloads",
                            name = "Descargas",
                            success = true,
                            deletedFiles = 1,
                            deletedBytes = 12,
                            skippedFiles = 0,
                            skippedBytes = 0,
                            message = null,
                        ),
                    ),
            )
    }
}
