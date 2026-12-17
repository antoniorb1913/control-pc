@file:Suppress("MagicNumber")

package io.github.antoniorb1913.controlpc.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import io.github.antoniorb1913.controlpc.monitoring.MonitoringChartBounds

internal class MonitoringFreeBoundsEditor(
    initialBounds: MonitoringChartBounds,
    private val canvasWidthPx: Float,
    private val canvasHeightPx: Float,
    private val minWidth: Float,
    private val minHeight: Float,
) {
    var currentBounds by mutableStateOf(initialBounds)
        private set
    var gestureActive by mutableStateOf(false)
        private set
    private var gestureStart: MonitoringChartBounds? = null
    private var resizeGesture = false

    fun beginMove() {
        begin(resize = false)
    }

    fun beginResize() {
        begin(resize = true)
    }

    fun update(total: Offset) {
        val start = gestureStart ?: return
        currentBounds = gestureBounds(start, total)
    }

    fun commit(
        total: Offset,
        chartId: String,
        onBoundsChanged: (String, MonitoringChartBounds) -> Unit,
    ) {
        val start = gestureStart ?: return
        val finalBounds = gestureBounds(start, total)
        currentBounds = finalBounds
        endGesture()
        onBoundsChanged(chartId, finalBounds)
    }

    fun cancel() {
        gestureStart?.let { currentBounds = it }
        endGesture()
    }

    private fun begin(resize: Boolean) {
        gestureStart = currentBounds
        resizeGesture = resize
        gestureActive = true
    }

    private fun gestureBounds(
        start: MonitoringChartBounds,
        total: Offset,
    ): MonitoringChartBounds =
        if (resizeGesture) {
            resizeBounds(start, total, canvasWidthPx, canvasHeightPx, minWidth, minHeight)
        } else {
            moveBounds(start, total, canvasWidthPx, canvasHeightPx)
        }

    private fun endGesture() {
        gestureStart = null
        gestureActive = false
    }
}

private fun moveBounds(
    start: MonitoringChartBounds,
    total: Offset,
    canvasWidthPx: Float,
    canvasHeightPx: Float,
): MonitoringChartBounds {
    val maxLeft = (1f - start.width).coerceAtLeast(0f)
    val maxTop = (1f - start.height).coerceAtLeast(0f)
    return start.copy(
        left = (start.left + total.x / canvasWidthPx).coerceIn(0f, maxLeft),
        top = (start.top + total.y / canvasHeightPx).coerceIn(0f, maxTop),
    )
}

private fun resizeBounds(
    start: MonitoringChartBounds,
    total: Offset,
    canvasWidthPx: Float,
    canvasHeightPx: Float,
    minWidth: Float,
    minHeight: Float,
): MonitoringChartBounds {
    val maxWidth = (1f - start.left).coerceAtLeast(0.001f)
    val maxHeight = (1f - start.top).coerceAtLeast(0.001f)
    val widthMin = minOf(minWidth, maxWidth)
    val heightMin = minOf(minHeight, maxHeight)
    return start.copy(
        width = (start.width + total.x / canvasWidthPx).coerceIn(widthMin, maxWidth),
        height = (start.height + total.y / canvasHeightPx).coerceIn(heightMin, maxHeight),
    )
}
