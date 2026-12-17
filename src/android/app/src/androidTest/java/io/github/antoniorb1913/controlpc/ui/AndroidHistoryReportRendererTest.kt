package io.github.antoniorb1913.controlpc.ui

import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.antoniorb1913.controlpc.history.HistoryReport
import io.github.antoniorb1913.controlpc.history.HistoryReportRow
import io.github.antoniorb1913.controlpc.history.HistoryReportSensorInfo
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.time.Instant
import java.time.ZoneOffset

@RunWith(AndroidJUnit4::class)
class AndroidHistoryReportRendererTest {
    @Test
    fun rendersAValidPdfWithoutCharts() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val now = Instant.parse("2026-12-17T17:00:00Z").toEpochMilli()
        val report =
            HistoryReport(
                pcName = "PC de pruebas",
                fromUtcMillis = now - 3_600_000L,
                toUtcMillis = now,
                resolutionSeconds = 60,
                generatedAtMillis = now,
                rows =
                    listOf(
                        HistoryReportRow(
                            sensor = HistoryReportSensorInfo("cpu-temp", "CPU", "Temperatura", "°C"),
                            hasData = true,
                            minimum = 40.0,
                            maximum = 60.0,
                            average = 50.0,
                            peakUtcMillis = now - 1_200_000L,
                        ),
                        HistoryReportRow(
                            sensor = HistoryReportSensorInfo("gpu-temp", "GPU", "Temperatura", "°C"),
                            hasData = false,
                            minimum = null,
                            maximum = null,
                            average = null,
                            peakUtcMillis = null,
                        ),
                    ),
            )
        val bytes =
            runBlocking {
                AndroidHistoryReportRenderer(context, ZoneOffset.UTC).render(report)
            }

        assertTrue(bytes.isNotEmpty())
        assertTrue(
            String(bytes, 0, minOf(PDF_SIGNATURE.length, bytes.size), Charsets.US_ASCII)
                .startsWith(PDF_SIGNATURE),
        )

        val file = File.createTempFile("controlpc-report", ".pdf", context.cacheDir)
        try {
            file.writeBytes(bytes)
            val descriptor = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
            val renderer = PdfRenderer(descriptor)
            try {
                assertTrue(renderer.pageCount >= 1)
            } finally {
                renderer.close()
                descriptor.close()
            }
        } finally {
            file.delete()
        }
    }

    private companion object {
        const val PDF_SIGNATURE = "%PDF-"
    }
}
