package io.github.antoniorb1913.controlpc.history

internal interface HistoryReportRenderer {
    suspend fun render(report: HistoryReport): ByteArray
}

internal interface HistoryReportFileStore {
    suspend fun save(
        fileName: String,
        bytes: ByteArray,
    ): HistoryReportFile
}
