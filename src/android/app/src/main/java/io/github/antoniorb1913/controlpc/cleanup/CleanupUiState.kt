package io.github.antoniorb1913.controlpc.cleanup

internal data class CleanupUiState(
    val hasCleanupPermission: Boolean = false,
    val networkAvailable: Boolean = true,
    val preview: CleanupPreview? = null,
    val loading: Boolean = false,
    val loaded: Boolean = false,
    val error: CleanupFailure? = null,
    val selectedIds: Set<String> = emptySet(),
    val executing: Boolean = false,
    val executionResult: CleanupExecutionResult? = null,
    val executionError: CleanupFailure? = null,
) {
    val permissionMissing: Boolean
        get() = !hasCleanupPermission || error?.kind == CleanupFailureKind.PermissionRequired

    val previewIsEmpty: Boolean
        get() = preview?.isEmpty == true

    val totalBytes: Long
        get() = preview?.totalBytes ?: 0L

    val totalFiles: Long
        get() = preview?.totalFiles ?: 0L

    val selectedCount: Int
        get() = preview?.selectableCategories?.count { category -> category.id in selectedIds } ?: 0

    val canRefresh: Boolean
        get() = hasCleanupPermission && networkAvailable && !loading && !executing

    val canExecute: Boolean
        get() =
            hasCleanupPermission &&
                networkAvailable &&
                preview != null &&
                selectedIds.isNotEmpty() &&
                !loading &&
                !executing
}

internal sealed interface CleanupAction {
    data object Refresh : CleanupAction

    data class ToggleCategory(
        val id: String,
    ) : CleanupAction

    data object Execute : CleanupAction

    data object DismissExecutionResult : CleanupAction

    data object DismissExecutionError : CleanupAction
}
