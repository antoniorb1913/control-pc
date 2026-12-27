package io.github.antoniorb1913.controlpc.ui

import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Locale

class MonitoringValueFormatTest {
    private val spanish = Locale.forLanguageTag("es-ES")

    @Test
    fun formatsMonitoringValuesWithTheirUnits() {
        assertEquals("50,7 °C", formatMonitoringValue(50.7, "°C", locale = spanish))
        assertEquals("1,55 V", formatMonitoringValue(1.55, "V", locale = spanish))
        assertEquals("13,158 W", formatMonitoringValue(13.158, "W", locale = spanish))
        assertEquals("—", formatMonitoringValue(null, "°C", locale = spanish))
    }

    @Test
    fun convertsSmallGigabyteRangeValuesToMegabytes() {
        assertEquals("512 MB", formatMonitoringValue(0.5, "GB", rangeLabel = true, locale = spanish))
    }
}
