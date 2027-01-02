package com.astroveda.app.ui.kundli

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PlanetColumnWidthsTest {

    private val weights = listOf(1.5f, 1.3f, 0.9f, 0.7f, 1.7f, 0.5f)

    @Test
    fun columnsKeepTheirSharesWhenEveryHeaderFits() {
        val widths = planetColumnWidths(listOf(30f, 30f, 30f, 20f, 40f, 10f), weights, 660f)
        listOf(150f, 130f, 90f, 70f, 170f, 50f).forEachIndexed { i, share -> assertEquals(share, widths[i], 0.01f) }
    }

    @Test
    fun aHeaderWiderThanItsShareGetsItsFullWidthFromTheSpareRoomOfOthers() {
        val headers = listOf(60f, 68f, 60f, 70f, 92f, 68f)
        val widths = planetColumnWidths(headers, weights, 660f)
        assertEquals(68f, widths[5], 0f)
        assertEquals(70f, widths[3], 0.01f)
        assertEquals(660f, widths.sum(), 0.01f)
        headers.indices.forEach { assertTrue(widths[it] >= headers[it] - 0.01f) }
    }

    @Test
    fun headersThatCannotAllFitAreNeverNarrowed() {
        val headers = listOf(120f, 130f, 120f, 150f, 180f, 130f)
        assertEquals(headers, planetColumnWidths(headers, weights, 660f))
    }
}
