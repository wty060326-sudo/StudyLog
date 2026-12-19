package com.studylog.app.ui.theme

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ColorGeneratorTest {

    @Test
    fun hexParseAndFormatRoundTrip() {
        val parsed = ColorGenerator.parseHexColor("#3B5BDB")
        assertNotNull(parsed)
        assertEquals(0xFF3B5BDBL, parsed)
        assertEquals("#3B5BDB", ColorGenerator.formatHexColor(parsed!!))
        assertNull(ColorGenerator.parseHexColor("INVALID"))
    }

    @Test
    fun generatedColorSchemesMaintainReadablePrimaryContrast() {
        val seeds = listOf(0xFF3B5BDBL, 0xFF10B981L, 0xFFF59E0BL, 0xFFE11D48L, 0xFF000000L, 0xFFFFFFFFL)
        for (seed in seeds) {
            val light = ColorGenerator.generateColorScheme(seed, darkTheme = false)
            val dark = ColorGenerator.generateColorScheme(seed, darkTheme = true)

            val lightContrast = ColorGenerator.contrastRatio(
                light.primary.value.shr(32).toLong() and 0xFFFFFFFFL,
                light.onPrimary.value.shr(32).toLong() and 0xFFFFFFFFL
            )
            val darkContrast = ColorGenerator.contrastRatio(
                dark.primary.value.shr(32).toLong() and 0xFFFFFFFFL,
                dark.onPrimary.value.shr(32).toLong() and 0xFFFFFFFFL
            )

            assertTrue("Light contrast too low for seed $seed: $lightContrast", lightContrast >= 4.5)
            assertTrue("Dark contrast too low for seed $seed: $darkContrast", darkContrast >= 4.5)
        }
    }
}
