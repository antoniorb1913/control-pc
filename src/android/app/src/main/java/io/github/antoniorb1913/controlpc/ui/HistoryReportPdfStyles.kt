@file:Suppress("MagicNumber")

package io.github.antoniorb1913.controlpc.ui

import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.text.TextPaint

internal class HistoryReportPdfStyles {
    val title = textPaint(18f, TEXT_COLOR, bold = true)
    val metadata = textPaint(9.5f, TEXT_COLOR)
    val tableHeader = textPaint(9f, TEXT_COLOR, bold = true)
    val cell = textPaint(9f, TEXT_COLOR)
    val hardware = textPaint(7.5f, MUTED_COLOR)
    val noData = textPaint(9f, MUTED_COLOR, italic = true)
    val footer = textPaint(8f, MUTED_COLOR)
    val headerFill =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = HEADER_FILL_COLOR
        }
    val divider =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 0.6f
            color = DIVIDER_COLOR
        }

    private companion object {
        val TEXT_COLOR = Color.rgb(31, 41, 55)
        val MUTED_COLOR = Color.rgb(75, 85, 99)
        val DIVIDER_COLOR = Color.rgb(209, 213, 219)
        val HEADER_FILL_COLOR = Color.rgb(243, 244, 246)
    }
}

private fun textPaint(
    size: Float,
    color: Int,
    bold: Boolean = false,
    italic: Boolean = false,
): TextPaint =
    TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = size
        this.color = color
        val style =
            when {
                bold && italic -> Typeface.BOLD_ITALIC
                bold -> Typeface.BOLD
                italic -> Typeface.ITALIC
                else -> Typeface.NORMAL
            }
        typeface = Typeface.create("sans-serif", style)
    }
