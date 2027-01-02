package com.astroveda.app.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertTrue
import org.junit.Test

class LinkContrastTest {

    private fun contrast(a: Color, b: Color): Float {
        val (hi, lo) = listOf(a.luminance(), b.luminance()).sortedDescending()
        return (hi + 0.05f) / (lo + 0.05f)
    }

    @Test
    fun linkTextReadsOnEveryLightSurface() {
        for (surface in listOf(White, Snow99, Snow97, Snow94, Amber95)) {
            assertTrue("$surface", contrast(Amber20, surface) >= 4.5f)
        }
    }

    @Test
    fun linkTextReadsOnEveryDarkSurface() {
        for (surface in listOf(Ink10, Ink15, Ink20, Ink25, Ink30)) {
            assertTrue("$surface", contrast(Amber90, surface) >= 4.5f)
        }
    }

    @Test
    fun theButtonYellowIsTooPaleForTextOnWhite() {
        assertTrue(contrast(Amber40, White) < 3f)
    }
}
