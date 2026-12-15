package io.github.antoniorb1913.controlpc.pairing

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DeviceNameValidatorTest {
    @Test
    fun trimsAndCollapsesSpaces() {
        assertEquals("Control PC", DeviceNameValidator.normalize("  Control    PC  "))
    }

    @Test
    fun rejectsEmptyNames() {
        assertNull(DeviceNameValidator.normalize(null))
        assertNull(DeviceNameValidator.normalize(""))
        assertNull(DeviceNameValidator.normalize("   "))
    }

    @Test
    fun acceptsNamesUpToMaximumLength() {
        val maximum = "a".repeat(80)

        assertEquals(maximum, DeviceNameValidator.normalize(maximum))
        assertNull(DeviceNameValidator.normalize("a".repeat(81)))
    }

    @Test
    fun acceptsSurrogatePairs() {
        assertEquals("Móvil 🚀", DeviceNameValidator.normalize(" Móvil 🚀 "))
    }

    @Test
    fun rejectsControlAndFormatCharacters() {
        assertNull(DeviceNameValidator.normalize("Móvil\nnuevo"))
        assertNull(DeviceNameValidator.normalize("Móvil\u0000"))
        assertNull(DeviceNameValidator.normalize("Móvil\u200B"))
        assertNull(DeviceNameValidator.normalize("Móvil\u2028nuevo"))
    }

    @Test
    fun rejectsUnpairedSurrogates() {
        assertNull(DeviceNameValidator.normalize("Móvil\uD83D"))
        assertNull(DeviceNameValidator.normalize("Móvil\uDE80"))
    }
}
