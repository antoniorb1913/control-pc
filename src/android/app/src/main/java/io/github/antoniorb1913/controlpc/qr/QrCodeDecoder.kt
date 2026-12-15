package io.github.antoniorb1913.controlpc.qr

import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.ReaderException
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeReader

internal data class LuminanceFrame(
    val bytes: ByteArray,
    val width: Int,
    val height: Int,
)

internal fun rotateLuminance(
    source: ByteArray,
    width: Int,
    height: Int,
    rotationDegrees: Int,
): LuminanceFrame {
    require(source.size == width * height) { "El tamaño de la imagen no coincide." }

    val normalizedRotation =
        ((rotationDegrees % FULL_ROTATION_DEGREES) + FULL_ROTATION_DEGREES) %
            FULL_ROTATION_DEGREES

    return when (normalizedRotation) {
        ROTATION_90_DEGREES -> {
            val output = ByteArray(source.size)

            for (newY in 0 until width) {
                for (newX in 0 until height) {
                    val sourceX = newY
                    val sourceY = height - 1 - newX
                    output[newY * height + newX] = source[sourceY * width + sourceX]
                }
            }

            LuminanceFrame(output, width = height, height = width)
        }

        ROTATION_180_DEGREES -> {
            val output = ByteArray(source.size)

            for (newY in 0 until height) {
                for (newX in 0 until width) {
                    val sourceX = width - 1 - newX
                    val sourceY = height - 1 - newY
                    output[newY * width + newX] = source[sourceY * width + sourceX]
                }
            }

            LuminanceFrame(output, width = width, height = height)
        }

        ROTATION_270_DEGREES -> {
            val output = ByteArray(source.size)

            for (newY in 0 until width) {
                for (newX in 0 until height) {
                    val sourceX = width - 1 - newY
                    val sourceY = newX
                    output[newY * height + newX] = source[sourceY * width + sourceX]
                }
            }

            LuminanceFrame(output, width = height, height = width)
        }

        else -> LuminanceFrame(source, width, height)
    }
}

private const val FULL_ROTATION_DEGREES = 360
private const val ROTATION_90_DEGREES = 90
private const val ROTATION_180_DEGREES = 180
private const val ROTATION_270_DEGREES = 270

internal object QrCodeDecoder {
    private val hints =
        mapOf<DecodeHintType, Any>(
            DecodeHintType.POSSIBLE_FORMATS to listOf(BarcodeFormat.QR_CODE),
            DecodeHintType.TRY_HARDER to true,
        )

    fun decode(frame: LuminanceFrame): String? {
        val source =
            PlanarYUVLuminanceSource(
                frame.bytes,
                frame.width,
                frame.height,
                0,
                0,
                frame.width,
                frame.height,
                false,
            )
        val bitmap = BinaryBitmap(HybridBinarizer(source))

        return try {
            QRCodeReader().decode(bitmap, hints).text
        } catch (_: ReaderException) {
            null
        }
    }
}
