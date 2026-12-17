package io.github.antoniorb1913.controlpc.ui

import android.content.Context
import io.github.antoniorb1913.controlpc.history.HistoryReport
import io.github.antoniorb1913.controlpc.history.HistoryReportRenderer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.ZoneId

internal class AndroidHistoryReportRenderer(
    context: Context,
    private val zoneId: ZoneId = ZoneId.systemDefault(),
) : HistoryReportRenderer {
    private val appContext = context.applicationContext ?: context

    override suspend fun render(report: HistoryReport): ByteArray =
        withContext(Dispatchers.IO) {
            HistoryReportPdfWriter(appContext, zoneId).write(report)
        }
}
