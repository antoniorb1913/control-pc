@file:Suppress("LongMethod", "MagicNumber", "TooManyFunctions")

package io.github.antoniorb1913.controlpc.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.antoniorb1913.controlpc.R
import io.github.antoniorb1913.controlpc.cleanup.CleanupAction
import io.github.antoniorb1913.controlpc.cleanup.CleanupCategory
import io.github.antoniorb1913.controlpc.cleanup.CleanupExecutionResult
import io.github.antoniorb1913.controlpc.cleanup.CleanupFailure
import io.github.antoniorb1913.controlpc.cleanup.CleanupFailureKind
import io.github.antoniorb1913.controlpc.cleanup.CleanupPreview
import io.github.antoniorb1913.controlpc.cleanup.CleanupUiState
import io.github.antoniorb1913.controlpc.ui.theme.ControlPcColors

@Composable
internal fun CleanupScreen(
    state: CleanupUiState,
    onAction: (CleanupAction) -> Unit,
    onRequestLocalNetwork: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var pendingConfirm by rememberSaveable { mutableStateOf(false) }
    val preview = state.preview
    val selectedCategories =
        preview
            ?.selectableCategories
            ?.filter { category -> category.id in state.selectedIds }
            .orEmpty()

    BackHandler(enabled = state.executing) { }
    LaunchedEffect(selectedCategories, state.loading) {
        if (pendingConfirm && (selectedCategories.isEmpty() || state.loading)) {
            pendingConfirm = false
        }
    }

    Box(modifier = modifier.fillMaxSize().testTag("cleanup-screen")) {
        InteriorBackdrop(
            accent = ControlPcColors.CleanupAccent,
            modifier = Modifier.matchParentSize(),
        )
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .safeDrawingPadding()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
        ) {
            CleanupTopBar(
                state = state,
                onBack = onBack,
                onRefresh = { onAction(CleanupAction.Refresh) },
            )
            PortraitHeaderSpacing()
            if (state.loading && preview != null) {
                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth().height(2.dp).testTag("cleanup-refreshing"),
                    color = ControlPcColors.CleanupAccent,
                    trackColor = ControlPcColors.Track,
                )
            }
            Box(modifier = Modifier.fillMaxWidth().weight(1f).padding(top = 6.dp)) {
                CleanupBody(
                    state = state,
                    preview = preview,
                    selectedCategories = selectedCategories,
                    onAction = onAction,
                    onRequestLocalNetwork = onRequestLocalNetwork,
                    onRequestConfirm = { pendingConfirm = true },
                )
            }
        }
        if (state.executing) {
            CleanupExecutingOverlay(Modifier.matchParentSize())
        }
    }

    if (pendingConfirm) {
        CleanupConfirmDialog(
            selectedCategories = selectedCategories,
            onConfirm = {
                pendingConfirm = false
                onAction(CleanupAction.Execute)
            },
            onDismiss = { pendingConfirm = false },
        )
    }

    state.executionResult?.let { result ->
        CleanupResultDialog(
            result = result,
            onClose = { onAction(CleanupAction.DismissExecutionResult) },
        )
    }

    state.executionError?.let { failure ->
        CleanupExecutionErrorDialog(
            failure = failure,
            onClose = { onAction(CleanupAction.DismissExecutionError) },
            onRefresh = {
                onAction(CleanupAction.DismissExecutionError)
                onAction(CleanupAction.Refresh)
            },
        )
    }
}

@Composable
private fun CleanupBody(
    state: CleanupUiState,
    preview: CleanupPreview?,
    selectedCategories: List<CleanupCategory>,
    onAction: (CleanupAction) -> Unit,
    onRequestLocalNetwork: () -> Unit,
    onRequestConfirm: () -> Unit,
) {
    when {
        state.permissionMissing -> {
            CleanupMessageState(
                title = stringResource(R.string.cleanup_permission_title),
                body = stringResource(R.string.cleanup_permission_body),
                accent = ControlPcColors.Warning,
                tag = "cleanup-permission-missing",
            )
        }

        !state.networkAvailable -> {
            CleanupMessageState(
                title = stringResource(R.string.cleanup_network_title),
                body = stringResource(R.string.cleanup_network_body),
                accent = ControlPcColors.Warning,
                tag = "cleanup-network-missing",
                action = {
                    InteriorTextButton(
                        text = stringResource(R.string.cleanup_request_local_network),
                        onClick = onRequestLocalNetwork,
                        accent = ControlPcColors.CleanupAccent,
                        modifier = Modifier.testTag("cleanup-request-local-network"),
                    )
                },
            )
        }

        preview != null -> {
            CleanupLoadedContent(
                state = state,
                preview = preview,
                selectedCategories = selectedCategories,
                onAction = onAction,
                onRequestConfirm = onRequestConfirm,
            )
        }

        state.error != null -> {
            CleanupMessageState(
                title = stringResource(R.string.cleanup_error_title),
                body = cleanupFailureText(state.error),
                accent = ControlPcColors.Error,
                tag = "cleanup-error",
                action = {
                    InteriorTextButton(
                        text = stringResource(R.string.cleanup_retry),
                        onClick = { onAction(CleanupAction.Refresh) },
                        accent = ControlPcColors.CleanupAccent,
                        modifier = Modifier.testTag("cleanup-retry"),
                    )
                },
            )
        }

        else -> CleanupLoadingState()
    }
}

@Composable
private fun CleanupTopBar(
    state: CleanupUiState,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        InteriorTextButton(
            text = stringResource(R.string.back),
            onClick = onBack,
            accent = ControlPcColors.CleanupAccent,
            enabled = !state.executing,
            compact = true,
            modifier = Modifier.testTag("cleanup-back"),
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = stringResource(R.string.dashboard_section_cleanup),
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.titleLarge,
            color = ControlPcColors.TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        InteriorTextButton(
            text = stringResource(R.string.cleanup_refresh),
            onClick = onRefresh,
            accent = ControlPcColors.CleanupAccent,
            enabled = state.canRefresh,
            compact = true,
            modifier = Modifier.testTag("cleanup-refresh"),
        )
    }
}

@Composable
private fun CleanupMessageState(
    title: String,
    body: String,
    accent: Color,
    tag: String,
    action: (@Composable () -> Unit)? = null,
) {
    Box(
        modifier = Modifier.fillMaxSize().testTag(tag),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            CleanupIllustration(
                modifier = Modifier.size(84.dp),
            )
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = accent,
                textAlign = TextAlign.Center,
            )
            Text(
                text = body,
                style = MaterialTheme.typography.bodyMedium,
                color = ControlPcColors.TextSecondary,
                textAlign = TextAlign.Center,
            )
            action?.invoke()
        }
    }
}

@Composable
private fun CleanupLoadingState() {
    Box(
        modifier = Modifier.fillMaxSize().testTag("cleanup-loading"),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            CircularProgressIndicator(color = ControlPcColors.CleanupAccent)
            Text(
                text = stringResource(R.string.cleanup_loading),
                style = MaterialTheme.typography.bodyMedium,
                color = ControlPcColors.TextSecondary,
            )
        }
    }
}

@Composable
private fun CleanupLoadedContent(
    state: CleanupUiState,
    preview: CleanupPreview,
    selectedCategories: List<CleanupCategory>,
    onAction: (CleanupAction) -> Unit,
    onRequestConfirm: () -> Unit,
) {
    if (preview.isEmpty && preview.categories.all { category -> category.available }) {
        CleanupEmptyState()
        return
    }

    Column(modifier = Modifier.fillMaxSize()) {
        CleanupSummary(preview)
        Spacer(modifier = Modifier.height(8.dp))
        Box(modifier = Modifier.fillMaxWidth().weight(1f)) {
            CleanupCategoryGrid(
                preview = preview,
                selectedIds = state.selectedIds,
                interactionsEnabled = !state.loading && !state.executing,
                onToggle = { id -> onAction(CleanupAction.ToggleCategory(id)) },
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        CleanupSelectionBar(
            state = state,
            selectedCategories = selectedCategories,
            onRequestExecute = onRequestConfirm,
        )
    }
}

@Composable
private fun CleanupSummary(preview: CleanupPreview) {
    Card(
        modifier =
            Modifier
                .fillMaxWidth()
                .testTag("cleanup-summary")
                .interiorGlassPanel(
                    accent = ControlPcColors.CleanupAccent,
                    cornerRadius = 22.dp,
                ),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
        shape = RoundedCornerShape(22.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = stringResource(R.string.cleanup_summary_title),
                    style = MaterialTheme.typography.labelMedium,
                    color = ControlPcColors.TextSecondary,
                )
                Text(
                    text = formatTransferSize(preview.totalBytes),
                    style = MaterialTheme.typography.titleLarge,
                    color = ControlPcColors.CleanupAccent,
                )
                if (preview.isEmpty) {
                    Text(
                        text = stringResource(R.string.cleanup_summary_empty),
                        style = MaterialTheme.typography.bodySmall,
                        color = ControlPcColors.Warning,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                } else {
                    Text(
                        text =
                            pluralStringResource(
                                R.plurals.cleanup_summary_files,
                                cleanupPluralCount(preview.totalFiles),
                                cleanupPluralCount(preview.totalFiles),
                            ),
                        style = MaterialTheme.typography.bodySmall,
                        color = ControlPcColors.TextSecondary,
                    )
                }
            }
            CleanupIllustration(
                modifier = Modifier.size(64.dp),
            )
        }
    }
}

@Composable
private fun CleanupCategoryGrid(
    preview: CleanupPreview,
    selectedIds: Set<String>,
    interactionsEnabled: Boolean,
    onToggle: (String) -> Unit,
) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val columns = if (maxWidth >= 600.dp) 2 else 1
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .testTag("cleanup-categories"),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            preview.categories.chunked(columns).forEach { rowItems ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    rowItems.forEach { category ->
                        CleanupCategoryCard(
                            category = category,
                            selected = category.id in selectedIds,
                            interactionsEnabled = interactionsEnabled,
                            onToggle = onToggle,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    if (columns == 2 && rowItems.size == 1) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun CleanupCategoryCard(
    category: CleanupCategory,
    selected: Boolean,
    interactionsEnabled: Boolean,
    onToggle: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val enabled = category.isSelectable && interactionsEnabled
    Card(
        modifier =
            modifier
                .fillMaxWidth()
                .testTag("cleanup-category-${category.id}")
                .interiorGlassPanel(
                    accent =
                        if (selected) {
                            ControlPcColors.CleanupAccent
                        } else {
                            ControlPcColors.CleanupDeep
                        },
                    cornerRadius = 18.dp,
                    elevated = selected,
                ).toggleable(
                    value = selected,
                    enabled = enabled,
                    role = Role.Checkbox,
                    onValueChange = { onToggle(category.id) },
                ),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Checkbox(
                checked = selected,
                onCheckedChange = null,
                enabled = enabled,
                colors =
                    CheckboxDefaults.colors(
                        checkedColor = ControlPcColors.CleanupAccent,
                        checkmarkColor = Color(0xFF002218),
                        uncheckedColor = ControlPcColors.TextSecondary,
                    ),
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = category.name,
                    style = MaterialTheme.typography.titleSmall,
                    color =
                        if (category.available) {
                            ControlPcColors.TextPrimary
                        } else {
                            ControlPcColors.TextSecondary
                        },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                when {
                    !category.available -> {
                        Text(
                            text =
                                category.unavailableReason
                                    ?: stringResource(R.string.cleanup_category_unavailable),
                            style = MaterialTheme.typography.bodySmall,
                            color = ControlPcColors.Warning,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    category.files <= 0 -> {
                        Text(
                            text = stringResource(R.string.cleanup_category_empty),
                            style = MaterialTheme.typography.bodySmall,
                            color = ControlPcColors.TextSecondary,
                        )
                    }

                    else -> {
                        Text(
                            text =
                                stringResource(
                                    R.string.cleanup_category_summary,
                                    formatTransferSize(category.bytes),
                                    cleanupFileCountLabel(category.files),
                                ),
                            style = MaterialTheme.typography.bodySmall,
                            color = ControlPcColors.TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CleanupSelectionBar(
    state: CleanupUiState,
    selectedCategories: List<CleanupCategory>,
    onRequestExecute: () -> Unit,
) {
    val selectedCount = selectedCategories.size
    val selectionText =
        if (selectedCount == 0) {
            stringResource(R.string.cleanup_selection_empty)
        } else {
            pluralStringResource(
                R.plurals.cleanup_selection_selected,
                selectedCount,
                selectedCount,
                formatTransferSize(selectedCategories.sumOf { category -> category.bytes }),
            )
        }

    Card(
        modifier =
            Modifier
                .fillMaxWidth()
                .testTag("cleanup-selection-bar")
                .interiorGlassPanel(
                    accent = ControlPcColors.CleanupAccent,
                    cornerRadius = 22.dp,
                ),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
        shape = RoundedCornerShape(22.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = selectionText,
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.bodySmall,
                color = ControlPcColors.TextSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            InteriorTextButton(
                text = stringResource(R.string.cleanup_execute),
                onClick = onRequestExecute,
                accent = ControlPcColors.CleanupAccent,
                enabled = state.canExecute,
                modifier = Modifier.testTag("cleanup-execute"),
            )
        }
    }
}

@Composable
private fun CleanupEmptyState() {
    Box(
        modifier = Modifier.fillMaxSize().testTag("cleanup-empty"),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            CleanupIllustration(modifier = Modifier.size(150.dp))
            Text(
                text = stringResource(R.string.cleanup_dashboard_empty),
                style = MaterialTheme.typography.titleLarge,
                color = ControlPcColors.CleanupAccent,
            )
            Text(
                text = stringResource(R.string.cleanup_dashboard_empty_detail),
                style = MaterialTheme.typography.bodyMedium,
                color = ControlPcColors.TextSecondary,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun CleanupExecutingOverlay(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier =
                Modifier
                    .matchParentSize()
                    .background(Color.Black.copy(alpha = OVERLAY_SCRIM_ALPHA))
                    .pointerInput(Unit) {
                        awaitPointerEventScope {
                            while (true) {
                                awaitPointerEvent().changes.forEach { change -> change.consume() }
                            }
                        }
                    },
        )
        Card(
            modifier =
                Modifier
                    .padding(horizontal = 24.dp)
                    .widthIn(max = 380.dp)
                    .fillMaxWidth()
                    .testTag("cleanup-executing")
                    .interiorGlassPanel(
                        accent = ControlPcColors.CleanupAccent,
                        cornerRadius = 26.dp,
                    ),
            shape = RoundedCornerShape(26.dp),
            colors = CardDefaults.cardColors(containerColor = Color.Transparent),
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                CleanupIllustration(
                    modifier = Modifier.size(60.dp),
                )
                Text(
                    text = stringResource(R.string.cleanup_executing_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = ControlPcColors.TextPrimary,
                )
                Text(
                    text = stringResource(R.string.cleanup_executing_detail),
                    style = MaterialTheme.typography.bodyMedium,
                    color = ControlPcColors.TextSecondary,
                    textAlign = TextAlign.Center,
                )
                CircularProgressIndicator(color = ControlPcColors.CleanupAccent)
            }
        }
    }
}

@Composable
private fun CleanupConfirmDialog(
    selectedCategories: List<CleanupCategory>,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    InteriorAlertDialog(
        accent = ControlPcColors.CleanupAccent,
        modifier = Modifier.testTag("cleanup-confirm-dialog"),
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.cleanup_confirm_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.cleanup_confirm_intro))
                selectedCategories.forEach { category ->
                    Text(
                        text =
                            stringResource(
                                R.string.cleanup_category_line,
                                category.name,
                                formatTransferSize(category.bytes),
                            ),
                    )
                }
                Text(stringResource(R.string.cleanup_confirm_warning))
            }
        },
        confirmButton = {
            InteriorTextButton(
                text = stringResource(R.string.cleanup_execute),
                onClick = onConfirm,
                accent = ControlPcColors.Error,
                compact = true,
                modifier = Modifier.testTag("cleanup-confirm-execute"),
            )
        },
        dismissButton = {
            InteriorTextButton(
                text = stringResource(R.string.cancel),
                onClick = onDismiss,
                accent = ControlPcColors.TextSecondary,
                compact = true,
                modifier = Modifier.testTag("cleanup-confirm-cancel"),
            )
        },
    )
}

@Composable
private fun CleanupResultDialog(
    result: CleanupExecutionResult,
    onClose: () -> Unit,
) {
    val title =
        stringResource(
            if (result.failedCategories.isEmpty()) {
                R.string.cleanup_result_success
            } else {
                R.string.cleanup_result_partial
            },
        )

    InteriorAlertDialog(
        accent = ControlPcColors.CleanupAccent,
        modifier = Modifier.testTag("cleanup-result-dialog"),
        onDismissRequest = onClose,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (result.successfulCategories.isNotEmpty()) {
                    Text(
                        text =
                            stringResource(
                                R.string.cleanup_result_deleted,
                                cleanupFileCountLabel(result.deletedFiles),
                                formatTransferSize(result.deletedBytes),
                            ),
                    )
                }
                if (result.skippedFiles > 0) {
                    Text(
                        text =
                            stringResource(
                                R.string.cleanup_result_skipped,
                                cleanupFileCountLabel(result.skippedFiles),
                                formatTransferSize(result.skippedBytes),
                            ),
                    )
                }
                result.failedCategories.forEach { category ->
                    Text(
                        text =
                            stringResource(
                                R.string.cleanup_category_line,
                                category.name,
                                category.message ?: stringResource(R.string.cleanup_result_category_failed),
                            ),
                        color = ControlPcColors.Error,
                    )
                }
            }
        },
        confirmButton = {
            InteriorTextButton(
                text = stringResource(R.string.cleanup_result_close),
                onClick = onClose,
                accent = ControlPcColors.CleanupAccent,
                compact = true,
                modifier = Modifier.testTag("cleanup-result-close"),
            )
        },
    )
}

@Composable
private fun CleanupExecutionErrorDialog(
    failure: CleanupFailure,
    onClose: () -> Unit,
    onRefresh: () -> Unit,
) {
    val needsRefresh =
        failure.kind == CleanupFailureKind.PreviewExpired ||
            failure.kind == CleanupFailureKind.CategoryUnavailable ||
            failure.kind == CleanupFailureKind.Conflict

    InteriorAlertDialog(
        accent = ControlPcColors.CleanupAccent,
        modifier = Modifier.testTag("cleanup-execution-error"),
        onDismissRequest = onClose,
        title = { Text(stringResource(R.string.cleanup_execution_error_title)) },
        text = { Text(cleanupFailureText(failure)) },
        confirmButton = {
            InteriorTextButton(
                text = stringResource(R.string.cleanup_result_close),
                onClick = onClose,
                accent = ControlPcColors.CleanupAccent,
                compact = true,
                modifier = Modifier.testTag("cleanup-error-close"),
            )
        },
        dismissButton =
            if (needsRefresh) {
                {
                    InteriorTextButton(
                        text = stringResource(R.string.cleanup_refresh),
                        onClick = onRefresh,
                        accent = ControlPcColors.CleanupAccent,
                        compact = true,
                        modifier = Modifier.testTag("cleanup-error-refresh"),
                    )
                }
            } else {
                null
            },
    )
}

private const val OVERLAY_SCRIM_ALPHA = 0.58f
