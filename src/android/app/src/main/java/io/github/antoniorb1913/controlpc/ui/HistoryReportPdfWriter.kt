@file:Suppress("MagicNumber")

package io.github.antoniorb1913.controlpc.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.pdf.PdfDocument
import io.github.antoniorb1913.controlpc.R
import io.github.antoniorb1913.controlpc.history.HistoryReport
import io.github.antoniorb1913.controlpc.history.HistoryReportRow
import java.io.ByteArrayOutputStream
import java.time.ZoneId

internal class HistoryReportPdfWriter(
    private val context: Context,
    private val zoneId: ZoneId,
) {
    private val styles = HistoryReportPdfStyles()
    private val document = PdfDocument()
    private var page: PdfDocument.Page? = null
    private var canvas: Canvas? = null
    private var pageNumber = 0
    private var y = 0f

    fun write(report: HistoryReport): ByteArray {
        val output = ByteArrayOutputStream()
        try {
            startPage(report)
            report.rows.forEach { row ->
                ensureSpace(report)
                drawRow(row)
            }
            finishPage(report)
            document.writeTo(output)
        } finally {
            document.close()
        }
        return output.toByteArray()
    }

    private fun startPage(report: HistoryReport) {
        pageNumber += 1
        val pageInfo =
            PdfDocument.PageInfo
                .Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber)
                .create()
        val newPage = document.startPage(pageInfo)
        page = newPage
        canvas = newPage.canvas
        drawReportHeader(report, newPage.canvas)
        drawTableHeader(newPage.canvas)
        y = ROWS_START_Y
    }

    private fun drawReportHeader(
        report: HistoryReport,
        canvas: Canvas,
    ) {
        val pcName = report.pcName.trim().ifEmpty { context.getString(R.string.report_pdf_default_pc) }
        canvas.drawText(
            context.getString(R.string.report_pdf_title),
            MARGIN,
            TITLE_BASELINE,
            styles.title,
        )
        canvas.drawText(
            ellipsizeHistoryReportPdfText(
                context.getString(R.string.report_pdf_pc, pcName),
                styles.metadata,
                CONTENT_WIDTH,
            ),
            MARGIN,
            PC_BASELINE,
            styles.metadata,
        )
        val period =
            context.getString(
                R.string.report_pdf_period_local,
                formatHistoryReportDateTime(report.fromUtcMillis, zoneId),
                formatHistoryReportDateTime(report.toUtcMillis, zoneId),
            )
        canvas.drawText(period, MARGIN, PERIOD_BASELINE, styles.metadata)
        canvas.drawText(
            context.getString(
                R.string.report_pdf_generated,
                formatHistoryReportDateTime(report.generatedAtMillis, zoneId),
            ),
            MARGIN,
            GENERATED_BASELINE,
            styles.metadata,
        )
        canvas.drawLine(MARGIN, HEADER_DIVIDER_Y, CONTENT_RIGHT, HEADER_DIVIDER_Y, styles.divider)
    }

    private fun drawTableHeader(canvas: Canvas) {
        canvas.drawRect(
            MARGIN,
            TABLE_HEADER_TOP,
            CONTENT_RIGHT,
            TABLE_HEADER_BOTTOM,
            styles.headerFill,
        )
        canvas.drawText(
            context.getString(R.string.report_pdf_sensor_column),
            MARGIN + TEXT_COLUMN_PADDING,
            TABLE_HEADER_BASELINE,
            styles.tableHeader,
        )
        drawRightAlignedText(
            canvas = canvas,
            text = context.getString(R.string.report_pdf_min_column),
            right = MIN_COLUMN_RIGHT - TEXT_COLUMN_PADDING,
            baseline = TABLE_HEADER_BASELINE,
            paint = styles.tableHeader,
            maxWidth = VALUE_COLUMN_WIDTH - TEXT_COLUMN_PADDING * 2,
        )
        drawRightAlignedText(
            canvas = canvas,
            text = context.getString(R.string.report_pdf_max_column),
            right = MAX_COLUMN_RIGHT - TEXT_COLUMN_PADDING,
            baseline = TABLE_HEADER_BASELINE,
            paint = styles.tableHeader,
            maxWidth = VALUE_COLUMN_WIDTH - TEXT_COLUMN_PADDING * 2,
        )
        drawRightAlignedText(
            canvas = canvas,
            text = context.getString(R.string.report_pdf_average_column),
            right = AVERAGE_COLUMN_RIGHT - TEXT_COLUMN_PADDING,
            baseline = TABLE_HEADER_BASELINE,
            paint = styles.tableHeader,
            maxWidth = VALUE_COLUMN_WIDTH - TEXT_COLUMN_PADDING * 2,
        )
        canvas.drawText(
            context.getString(R.string.report_pdf_peak_column),
            PEAK_COLUMN_LEFT + TEXT_COLUMN_PADDING,
            TABLE_HEADER_BASELINE,
            styles.tableHeader,
        )
        canvas.drawLine(MARGIN, TABLE_HEADER_BOTTOM, CONTENT_RIGHT, TABLE_HEADER_BOTTOM, styles.divider)
    }

    private fun ensureSpace(report: HistoryReport) {
        if (y + ROW_HEIGHT > BODY_BOTTOM) {
            finishPage(report)
            startPage(report)
        }
    }

    private fun drawRow(row: HistoryReportRow) {
        val canvas = canvas ?: return
        drawSensorCells(canvas, row)
        drawValueCells(canvas, row)
        y += ROW_HEIGHT
        canvas.drawLine(MARGIN, y, CONTENT_RIGHT, y, styles.divider)
    }

    private fun drawSensorCells(
        canvas: Canvas,
        row: HistoryReportRow,
    ) {
        val hardwareName = row.sensor.hardwareName.trim()
        if (hardwareName.isNotEmpty()) {
            canvas.drawText(
                ellipsizeHistoryReportPdfText(
                    hardwareName,
                    styles.hardware,
                    SENSOR_COLUMN_WIDTH - TEXT_COLUMN_PADDING * 2,
                ),
                MARGIN + TEXT_COLUMN_PADDING,
                y + HARDWARE_BASELINE_OFFSET,
                styles.hardware,
            )
        }
        val rawSensorName = row.sensor.name
        val sensorName = if (rawSensorName.isBlank()) row.sensor.id else rawSensorName.trim()
        canvas.drawText(
            ellipsizeHistoryReportPdfText(
                sensorName,
                styles.cell,
                SENSOR_COLUMN_WIDTH - TEXT_COLUMN_PADDING * 2,
            ),
            MARGIN + TEXT_COLUMN_PADDING,
            y + SENSOR_BASELINE_OFFSET,
            styles.cell,
        )
    }

    private fun drawValueCells(
        canvas: Canvas,
        row: HistoryReportRow,
    ) {
        if (row.hasData) {
            drawRightAlignedText(
                canvas = canvas,
                text = formatMonitoringValue(row.minimum, row.sensor.unit),
                right = MIN_COLUMN_RIGHT - TEXT_COLUMN_PADDING,
                baseline = y + VALUE_BASELINE_OFFSET,
                paint = styles.cell,
                maxWidth = VALUE_COLUMN_WIDTH - TEXT_COLUMN_PADDING * 2,
            )
            drawRightAlignedText(
                canvas = canvas,
                text = formatMonitoringValue(row.maximum, row.sensor.unit),
                right = MAX_COLUMN_RIGHT - TEXT_COLUMN_PADDING,
                baseline = y + VALUE_BASELINE_OFFSET,
                paint = styles.cell,
                maxWidth = VALUE_COLUMN_WIDTH - TEXT_COLUMN_PADDING * 2,
            )
            drawRightAlignedText(
                canvas = canvas,
                text = formatMonitoringValue(row.average, row.sensor.unit),
                right = AVERAGE_COLUMN_RIGHT - TEXT_COLUMN_PADDING,
                baseline = y + VALUE_BASELINE_OFFSET,
                paint = styles.cell,
                maxWidth = VALUE_COLUMN_WIDTH - TEXT_COLUMN_PADDING * 2,
            )
            val peak = row.peakUtcMillis?.let { time -> formatHistoryReportPdfPeak(time, zoneId) }.orEmpty()
            canvas.drawText(
                ellipsizeHistoryReportPdfText(
                    peak,
                    styles.cell,
                    PEAK_COLUMN_WIDTH - TEXT_COLUMN_PADDING * 2,
                ),
                PEAK_COLUMN_LEFT + TEXT_COLUMN_PADDING,
                y + VALUE_BASELINE_OFFSET,
                styles.cell,
            )
        } else {
            canvas.drawText(
                context.getString(R.string.report_pdf_no_data),
                MIN_COLUMN_LEFT + TEXT_COLUMN_PADDING,
                y + VALUE_BASELINE_OFFSET,
                styles.noData,
            )
        }
    }

    private fun finishPage(report: HistoryReport) {
        val canvas = canvas ?: return
        val currentPage = page ?: return
        canvas.drawLine(MARGIN, FOOTER_LINE_Y, CONTENT_RIGHT, FOOTER_LINE_Y, styles.divider)
        canvas.drawText(
            context.getString(R.string.report_pdf_resolution, report.resolutionSeconds / MINUTE_SECONDS),
            MARGIN,
            FOOTER_BASELINE,
            styles.footer,
        )
        drawRightAlignedText(
            canvas = canvas,
            text = context.getString(R.string.report_pdf_page, pageNumber),
            right = CONTENT_RIGHT,
            baseline = FOOTER_BASELINE,
            paint = styles.footer,
            maxWidth = CONTENT_WIDTH,
        )
        document.finishPage(currentPage)
        page = null
        this.canvas = null
    }

    private fun drawRightAlignedText(
        canvas: Canvas,
        text: String,
        right: Float,
        baseline: Float,
        paint: android.text.TextPaint,
        maxWidth: Float,
    ) {
        val displayText = ellipsizeHistoryReportPdfText(text, paint, maxWidth)
        canvas.drawText(displayText, right - paint.measureText(displayText), baseline, paint)
    }

    private companion object {
        const val PAGE_WIDTH = 595
        const val PAGE_HEIGHT = 842
        const val MARGIN = 36f
        const val CONTENT_RIGHT = 559f
        const val CONTENT_WIDTH = CONTENT_RIGHT - MARGIN
        const val SENSOR_COLUMN_WIDTH = 190f
        const val VALUE_COLUMN_WIDTH = 84f
        const val PEAK_COLUMN_WIDTH = 81f
        const val MIN_COLUMN_LEFT = MARGIN + SENSOR_COLUMN_WIDTH
        const val MIN_COLUMN_RIGHT = MIN_COLUMN_LEFT + VALUE_COLUMN_WIDTH
        const val MAX_COLUMN_LEFT = MIN_COLUMN_RIGHT
        const val MAX_COLUMN_RIGHT = MAX_COLUMN_LEFT + VALUE_COLUMN_WIDTH
        const val AVERAGE_COLUMN_LEFT = MAX_COLUMN_RIGHT
        const val AVERAGE_COLUMN_RIGHT = AVERAGE_COLUMN_LEFT + VALUE_COLUMN_WIDTH
        const val PEAK_COLUMN_LEFT = AVERAGE_COLUMN_RIGHT
        const val TEXT_COLUMN_PADDING = 2f
        const val TITLE_BASELINE = 54f
        const val PC_BASELINE = 76f
        const val PERIOD_BASELINE = 92f
        const val GENERATED_BASELINE = 107f
        const val HEADER_DIVIDER_Y = 118f
        const val TABLE_HEADER_TOP = 128f
        const val TABLE_HEADER_BOTTOM = 146f
        const val TABLE_HEADER_BASELINE = 140f
        const val ROWS_START_Y = 146f
        const val ROW_HEIGHT = 30f
        const val HARDWARE_BASELINE_OFFSET = 10f
        const val SENSOR_BASELINE_OFFSET = 22f
        const val VALUE_BASELINE_OFFSET = 20f
        const val BODY_BOTTOM = 788f
        const val FOOTER_LINE_Y = 800f
        const val FOOTER_BASELINE = 817f
        const val MINUTE_SECONDS = 60
    }
}
