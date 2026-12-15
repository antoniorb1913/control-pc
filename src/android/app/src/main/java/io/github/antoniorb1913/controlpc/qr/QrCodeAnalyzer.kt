package io.github.antoniorb1913.controlpc.qr

import android.graphics.ImageFormat
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import java.util.concurrent.atomic.AtomicBoolean

internal class QrCodeAnalyzer(
    private val onQrCode: (String) -> Unit,
) : ImageAnalysis.Analyzer {
    private val delivered = AtomicBoolean(false)

    override fun analyze(image: ImageProxy) {
        try {
            if (delivered.get()) {
                return
            }

            val luminance = copyLuminance(image)
            val frame =
                rotateLuminance(
                    luminance,
                    image.width,
                    image.height,
                    image.imageInfo.rotationDegrees,
                )
            val content = QrCodeDecoder.decode(frame) ?: return

            if (delivered.compareAndSet(false, true)) {
                onQrCode(content)
            }
        } finally {
            image.close()
        }
    }

    private fun copyLuminance(image: ImageProxy): ByteArray {
        require(image.format == ImageFormat.YUV_420_888) {
            "El formato de imagen de la cámara no es compatible."
        }

        val plane = image.planes[0]
        val buffer = plane.buffer
        val width = image.width
        val height = image.height
        val rowStride = plane.rowStride
        val pixelStride = plane.pixelStride
        val baseOffset = buffer.position()
        val output = ByteArray(width * height)

        for (row in 0 until height) {
            for (column in 0 until width) {
                output[row * width + column] =
                    buffer.get(
                        baseOffset + row * rowStride + column * pixelStride,
                    )
            }
        }

        return output
    }
}
