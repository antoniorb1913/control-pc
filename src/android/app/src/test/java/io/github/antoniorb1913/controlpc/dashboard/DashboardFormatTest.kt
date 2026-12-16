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
    fun formatsBytesInGigabytesAndTerabytes() {
        assertEquals("1 GB", formatDashboardBytes(ONE_GIBIBYTE, spanish))
        assertEquals("1,5 GB", formatDashboardBytes(ONE_GIBIBYTE * 3 / 2, spanish))
        assertEquals("2 TB", formatDashboardBytes(ONE_GIBIBYTE * 2048, spanish))
        assertEquals("0 GB", formatDashboardBytes(-1, spanish))
    }

    @Test
    fun clampsGaugeProgressAndRejectsMissingValues() {
        assertEquals(0.5f, dashboardGaugeProgress(50.0)!!, 0.0001f)
        assertEquals(1f, dashboardGaugeProgress(150.0)!!, 0.0001f)
        assertEquals(0f, dashboardGaugeProgress(-10.0)!!, 0.0001f)
        assertNull(dashboardGaugeProgress(null))
        assertNull(dashboardGaugeProgress(Double.NaN))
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
