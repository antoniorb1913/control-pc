package io.github.antoniorb1913.controlpc.cleanup

internal const val CLEANUP_CATEGORY_RECYCLE_BIN = "recycle_bin"
internal const val CLEANUP_CATEGORY_DOWNLOADS = "downloads"
internal const val CLEANUP_CATEGORY_USER_TEMP = "user_temp"
internal const val CLEANUP_CATEGORY_WINDOWS_TEMP = "windows_temp"

internal data class CleanupPreview(
    val confirmationToken: String,
    val expiresAtUtcMillis: Long,
    val categories: List<CleanupCategory>,
) {
    val selectableCategories: List<CleanupCategory>
        get() = categories.filter { category -> category.isSelectable }

    val totalFiles: Long
        get() = categories.filter { category -> category.available }.sumOf { category -> category.files }

    val totalBytes: Long
        get() = categories.filter { category -> category.available }.sumOf { category -> category.bytes }

    val isEmpty: Boolean
        get() = selectableCategories.isEmpty()
}

internal data class CleanupCategory(
    val id: String,
    val name: String,
    val available: Boolean,
    val files: Long,
    val bytes: Long,
    val unavailableReason: String?,
) {
    val isSelectable: Boolean
        get() = available && files > 0
}

internal data class CleanupExecutionResult(
    val completedAtUtcMillis: Long,
    val categories: List<CleanupCategoryOutcome>,
) {
    val successfulCategories: List<CleanupCategoryOutcome>
        get() = categories.filter { category -> category.success }

    val failedCategories: List<CleanupCategoryOutcome>
        get() = categories.filterNot { category -> category.success }

    val deletedFiles: Long
        get() = successfulCategories.sumOf { category -> category.deletedFiles }

    val deletedBytes: Long
        get() = successfulCategories.sumOf { category -> category.deletedBytes }

    val skippedFiles: Long
        get() = successfulCategories.sumOf { category -> category.skippedFiles }

    val skippedBytes: Long
        get() = successfulCategories.sumOf { category -> category.skippedBytes }
}

internal data class CleanupCategoryOutcome(
    val id: String,
    val name: String,
    val success: Boolean,
    val deletedFiles: Long,
    val deletedBytes: Long,
    val skippedFiles: Long,
    val skippedBytes: Long,
    val message: String?,
)

internal enum class CleanupFailureKind {
    MissingPairing,
    PermissionRequired,
    Network,
    SecureConnection,
    Unauthorized,
    InvalidRequest,
    PreviewExpired,
    CategoryUnavailable,
    Conflict,
    Unavailable,
    Server,
    InvalidResponse,
}

internal data class CleanupFailure(
    val kind: CleanupFailureKind,
    val code: String? = null,
)

internal class CleanupApiException(
    val failure: CleanupFailure,
    cause: Throwable? = null,
) : Exception(cause)
