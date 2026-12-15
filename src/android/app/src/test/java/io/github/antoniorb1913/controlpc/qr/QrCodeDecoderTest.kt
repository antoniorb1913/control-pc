package io.github.antoniorb1913.controlpc.qr

import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test

class QrCodeDecoderTest {
    @Test
    fun rotatesLuminanceClockwiseInNinetyDegreeSteps() {
        val source = byteArrayOf(0, 1, 2, 3, 4, 5)

        val rotated90 = rotateLuminance(source, width = 2, height = 3, rotationDegrees = 90)
        val rotated180 = rotateLuminance(source, width = 2, height = 3, rotationDegrees = 180)
        val rotated270 = rotateLuminance(source, width = 2, height = 3, rotationDegrees = 270)

        assertArrayEquals(byteArrayOf(4, 2, 0, 5, 3, 1), rotated90.bytes)
        assertEquals(3, rotated90.width)
        assertEquals(2, rotated90.height)
        assertArrayEquals(byteArrayOf(5, 4, 3, 2, 1, 0), rotated180.bytes)
        assertEquals(2, rotated180.width)
        assertEquals(3, rotated180.height)
        assertArrayEquals(byteArrayOf(1, 3, 5, 0, 2, 4), rotated270.bytes)
        assertEquals(3, rotated270.width)
        assertEquals(2, rotated270.height)
    }

    @Test
    fun leavesLuminanceUnchangedWhenNoRotationIsNeeded() {
        val source = byteArrayOf(0, 1, 2, 3, 4, 5)

        val frame = rotateLuminance(source, width = 2, height = 3, rotationDegrees = 360)

        assertArrayEquals(source, frame.bytes)
        assertEquals(2, frame.width)
        assertEquals(3, frame.height)
    }

    @Test
    fun rejectsMismatchedLuminanceSize() {
        assertThrows(IllegalArgumentException::class.java) {
            rotateLuminance(byteArrayOf(1, 2, 3), width = 2, height = 2, rotationDegrees = 0)
        }
    }

    @Test
    fun decodesGeneratedQrCode() {
        val frame = qrLuminance("controlpc-test")

        assertEquals("controlpc-test", QrCodeDecoder.decode(frame))
    }

    @Test
    fun decodesQrCodeInEveryRotation() {
        val frame = qrLuminance("controlpc-test")

        for (rotation in listOf(90, 180, 270)) {
            val rotated = rotateLuminance(frame.bytes, frame.width, frame.height, rotation)
            assertEquals("controlpc-test", QrCodeDecoder.decode(rotated))
        }
    }

    @Test
    fun returnsNullWhenNoQrCodeIsPresent() {
        val blank = LuminanceFrame(ByteArray(100 * 100) { 0xFF.toByte() }, 100, 100)

        assertNull(QrCodeDecoder.decode(blank))
    }

    private fun qrLuminance(content: String): LuminanceFrame {
        val size = 240
        val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, size, size)
        val bytes =
            ByteArray(size * size) { index ->
                val column = index % size
                val row = index / size

                if (matrix[column, row]) 0.toByte() else 0xFF.toByte()
            }

        return LuminanceFrame(bytes, size, size)
    }
}
