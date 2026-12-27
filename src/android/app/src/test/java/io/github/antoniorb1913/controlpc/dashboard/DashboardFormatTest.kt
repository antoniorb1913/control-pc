package io.github.antoniorb1913.controlpc.dashboard

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.Locale

class DashboardFormatTest {
    private val spanish = Locale.forLanguageTag("es-ES")

    @Test
    fun formatsDecimalsWithTheRequestedLocale() {
        assertEquals("12,3", formatDashboardNumber(12.34, spanish))
        assertEquals("12", formatDashboardNumber(12.0, spanish))
    }

    @Test
    fun formatsSensorsWithPrecisionForEachMagnitude() {
        assertEquals("61,8", formatSensorNumber(61.8125, "°C", spanish))
        assertEquals("50", formatSensorNumber(50.0, "°C", spanish))
        assertEquals("34,6", formatSensorNumber(34.62, "%", spanish))
        assertEquals("1,55", formatSensorNumber(1.55, "V", spanish))
        assertEquals("1,234", formatSensorNumber(1.234, "A", spanish))
        assertEquals("13,158", formatSensorNumber(13.158, "W", spanish))
        assertEquals("17,04", formatSensorNumber(17.040588, "GB", spanish))
        assertEquals("156,79", formatSensorNumber(156.793, "MB", spanish))
        assertEquals("915", formatSensorNumber(915.0, "RPM", spanish))
    }

    @Test
    fun formatsBytesInGigabytesAndTerabytes() {
        assertEquals("1 GB", formatDashboardBytes(ONE_GIBIBYTE, spanish))
        assertEquals("1,5 GB", formatDashboardBytes(ONE_GIBIBYTE * 3 / 2, spanish))
        assertEquals("2 TB", formatDashboardBytes(ONE_GIBIBYTE * 2048, spanish))
        assertEquals("0 GB", formatDashboardBytes(-1, spanish))
    }

    @Test
    fun extractsDriveLetterFromDocumentedVolumeId() {
        assertEquals("C:", dashboardVolumeDriveLetter("volume:C:"))
        assertNull(dashboardVolumeDriveLetter("volume:CC:"))
        assertNull(dashboardVolumeDriveLetter("volume:"))
        assertNull(dashboardVolumeDriveLetter("C:"))
    }

    private companion object {
        const val ONE_GIBIBYTE = 1024L * 1024L * 1024L
    }
}
