package io.github.antoniorb1913.controlpc.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.antoniorb1913.controlpc.cleanup.CleanupAction
import io.github.antoniorb1913.controlpc.cleanup.CleanupCategory
import io.github.antoniorb1913.controlpc.cleanup.CleanupCategoryOutcome
import io.github.antoniorb1913.controlpc.cleanup.CleanupExecutionResult
import io.github.antoniorb1913.controlpc.cleanup.CleanupFailure
import io.github.antoniorb1913.controlpc.cleanup.CleanupFailureKind
import io.github.antoniorb1913.controlpc.cleanup.CleanupPreview
import io.github.antoniorb1913.controlpc.cleanup.CleanupUiState
import io.github.antoniorb1913.controlpc.ui.theme.ControlPcTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CleanupScreenTest {
    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun categoriesShowSizesAndTogglingDispatchesTheAction() {
        val actions = mutableListOf<CleanupAction>()
        render(state = loadedState(), actions = actions)

        composeTestRule.onNodeWithTag("cleanup-summary").assertIsDisplayed()
        composeTestRule.onNodeWithText("Basura acumulada · solo PC").assertIsDisplayed()
        composeTestRule.onNodeWithTag("cleanup-category-downloads").performScrollTo().performClick()

        composeTestRule.onNodeWithTag("cleanup-category-downloads").assertIsDisplayed()
        assertEquals(listOf(CleanupAction.ToggleCategory("downloads")), actions)
    }

    @Test
    fun selectedCategoriesAreSummarizedAndNeedConfirmation() {
        val state = loadedState(selectedIds = setOf("downloads"))
        val actions = mutableListOf<CleanupAction>()
        render(state = state, actions = actions)

        composeTestRule.onNodeWithText("1 categoría seleccionada · 1 GB").assertIsDisplayed()
        composeTestRule.onNodeWithTag("cleanup-execute").assertIsEnabled().performClick()

        composeTestRule.onNodeWithTag("cleanup-confirm-dialog").assertIsDisplayed()
        composeTestRule.onNodeWithText("¿Limpiar el PC?").assertIsDisplayed()
        composeTestRule.onNodeWithText("Descargas: 1 GB").assertIsDisplayed()
        composeTestRule
            .onNodeWithText("No se puede deshacer. Se conservan las carpetas y se omiten los archivos en uso.")
            .assertIsDisplayed()

        composeTestRule.onNodeWithTag("cleanup-confirm-cancel").performClick()
        composeTestRule.onNodeWithTag("cleanup-confirm-dialog").assertDoesNotExist()
        assertTrue(actions.none { action -> action == CleanupAction.Execute })

        composeTestRule.onNodeWithTag("cleanup-execute").performClick()
        composeTestRule.onNodeWithTag("cleanup-confirm-execute").performClick()
        composeTestRule.runOnIdle {
            assertEquals(CleanupAction.Execute, actions.last())
        }
    }

    @Test
    fun emptyPreviewShowsTheEmptyState() {
        val categories =
            listOf(
                cleanupCategory("recycle_bin", "Papelera de reciclaje", files = 0, bytes = 0),
                cleanupCategory("downloads", "Descargas", files = 0, bytes = 0),
                cleanupCategory("user_temp", "Temporales del usuario", files = 0, bytes = 0),
                cleanupCategory("windows_temp", "Temporales de Windows", files = 0, bytes = 0),
            )

        render(state = loadedState(categories = categories))

        composeTestRule.onNodeWithTag("cleanup-empty").assertIsDisplayed()
        composeTestRule.onNodeWithText("Todo limpio").assertIsDisplayed()
        composeTestRule.onNodeWithTag("cleanup-execute").assertDoesNotExist()
    }

    @Test
    fun missingPermissionShowsThePermissionGate() {
        render(state = CleanupUiState(hasCleanupPermission = false))

        composeTestRule.onNodeWithTag("cleanup-permission-missing").assertIsDisplayed()
        composeTestRule.onNodeWithText("Falta el permiso de limpieza").assertIsDisplayed()
        composeTestRule.onNodeWithTag("cleanup-execute").assertDoesNotExist()
    }

    @Test
    fun missingLocalNetworkPermissionCanBeRequested() {
        var requested = false
        render(
            state =
                CleanupUiState(
                    hasCleanupPermission = true,
                    networkAvailable = false,
                ),
            onRequestLocalNetwork = { requested = true },
        )

        composeTestRule.onNodeWithTag("cleanup-network-missing").assertIsDisplayed()
        composeTestRule.onNodeWithTag("cleanup-request-local-network").performScrollTo().performClick()
        composeTestRule.runOnIdle { assertTrue(requested) }
    }

    @Test
    fun previewErrorCanBeRetried() {
        val actions = mutableListOf<CleanupAction>()
        render(
            state =
                CleanupUiState(
                    hasCleanupPermission = true,
                    networkAvailable = true,
                    error = CleanupFailure(CleanupFailureKind.Network),
                ),
            actions = actions,
        )

        composeTestRule.onNodeWithTag("cleanup-error").assertIsDisplayed()
        composeTestRule.onNodeWithTag("cleanup-retry").performScrollTo().performClick()
        composeTestRule.runOnIdle {
            assertEquals(listOf<CleanupAction>(CleanupAction.Refresh), actions)
        }
    }

    @Test
    fun initialPreviewShowsTheLoadingState() {
        render(
            state =
                CleanupUiState(
                    hasCleanupPermission = true,
                    networkAvailable = true,
                    loading = true,
                ),
        )

        composeTestRule.onNodeWithTag("cleanup-loading").assertIsDisplayed()
        composeTestRule.onNodeWithText("Consultando la limpieza del PC…").assertIsDisplayed()
    }

    @Test
    fun executionShowsTheProgressOverlay() {
        render(
            state =
                loadedState(
                    selectedIds = setOf("downloads"),
                    executing = true,
                ),
        )

        composeTestRule.onNodeWithTag("cleanup-executing").assertIsDisplayed()
        composeTestRule.onNodeWithText("Limpiando el PC…").assertIsDisplayed()
    }

    @Test
    fun resultDialogShowsCountsAndFailures() {
        val actions = mutableListOf<CleanupAction>()
        val result =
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
                            skippedFiles = 2,
                            skippedBytes = 4,
                            message = null,
                        ),
                        CleanupCategoryOutcome(
                            id = "windows_temp",
                            name = "Temporales de Windows",
                            success = false,
                            deletedFiles = 0,
                            deletedBytes = 0,
                            skippedFiles = 0,
                            skippedBytes = 0,
                            message = "No se pudo limpiar.",
                        ),
                    ),
            )

        render(
            state = loadedState(executionResult = result),
            actions = actions,
        )

        composeTestRule.onNodeWithTag("cleanup-result-dialog").assertIsDisplayed()
        composeTestRule.onNodeWithText("Limpieza terminada con avisos").assertIsDisplayed()
        composeTestRule.onNodeWithText("Se eliminaron 1 archivo (12 B).").assertIsDisplayed()
        composeTestRule
            .onNodeWithText("No se pudieron eliminar 2 archivos (4 B) porque están en uso o sin permisos.")
            .assertIsDisplayed()
        composeTestRule.onNodeWithText("Temporales de Windows: No se pudo limpiar.").assertIsDisplayed()
        composeTestRule.onNodeWithTag("cleanup-result-close").performClick()
        composeTestRule.runOnIdle {
            assertEquals(listOf<CleanupAction>(CleanupAction.DismissExecutionResult), actions)
        }
    }

    @Test
    fun expiredExecutionCanBeRefreshedFromTheErrorDialog() {
        val actions = mutableListOf<CleanupAction>()
        render(
            state =
                loadedState(
                    executionError = CleanupFailure(CleanupFailureKind.PreviewExpired),
                ),
            actions = actions,
        )

        composeTestRule.onNodeWithTag("cleanup-execution-error").assertIsDisplayed()
        composeTestRule
            .onNodeWithText("La vista previa ha caducado. Actualiza e inténtalo de nuevo.")
            .assertIsDisplayed()
        composeTestRule.onNodeWithTag("cleanup-error-refresh").performClick()
        composeTestRule.runOnIdle {
            assertEquals(
                listOf<CleanupAction>(
                    CleanupAction.DismissExecutionError,
                    CleanupAction.Refresh,
                ),
                actions,
            )
        }
    }

    private fun render(
        state: CleanupUiState,
        actions: MutableList<CleanupAction> = mutableListOf(),
        onRequestLocalNetwork: () -> Unit = {},
    ) {
        composeTestRule.setContent {
            ControlPcTheme {
                CleanupScreen(
                    state = state,
                    onAction = { action -> actions += action },
                    onRequestLocalNetwork = onRequestLocalNetwork,
                    onBack = {},
                )
            }
        }
        composeTestRule.waitForIdle()
    }

    private fun loadedState(
        categories: List<CleanupCategory> = defaultCategories(),
        selectedIds: Set<String> = emptySet(),
        executing: Boolean = false,
        executionResult: CleanupExecutionResult? = null,
        executionError: CleanupFailure? = null,
    ): CleanupUiState =
        CleanupUiState(
            hasCleanupPermission = true,
            networkAvailable = true,
            loaded = true,
            preview =
                CleanupPreview(
                    confirmationToken = "token-1",
                    expiresAtUtcMillis = 1_800_000_000_000L,
                    categories = categories,
                ),
            selectedIds = selectedIds,
            executing = executing,
            executionResult = executionResult,
            executionError = executionError,
        )

    private fun defaultCategories(): List<CleanupCategory> =
        listOf(
            cleanupCategory(
                id = "recycle_bin",
                name = "Papelera de reciclaje",
                files = 4,
                bytes = 1024,
            ),
            cleanupCategory(
                id = "downloads",
                name = "Descargas",
                files = 1,
                bytes = 1_073_741_824,
            ),
            cleanupCategory(
                id = "user_temp",
                name = "Temporales del usuario",
                files = 0,
                bytes = 0,
            ),
            cleanupCategory(
                id = "windows_temp",
                name = "Temporales de Windows",
                available = false,
                files = 0,
                bytes = 0,
                unavailableReason = "El ayudante de limpieza no está disponible.",
            ),
        )

    private fun cleanupCategory(
        id: String,
        name: String,
        available: Boolean = true,
        files: Long,
        bytes: Long,
        unavailableReason: String? = null,
    ): CleanupCategory =
        CleanupCategory(
            id = id,
            name = name,
            available = available,
            files = files,
            bytes = bytes,
            unavailableReason = unavailableReason,
        )
}
