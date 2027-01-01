package com.astroveda.app.ui.reports

import com.astroveda.core.DailyLucky
import com.astroveda.core.Lucky
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LuckyElementsTest {

    private val natal = Lucky("green", 5, 3)

    @Test
    fun theDaysColourAndNumberReplaceTheLifelongOnes() {
        val day = DailyLucky("pink", "Venus", 9, "Mars", emptyList())
        assertEquals(
            LuckyElements("Lucky today", "pink", 9, null),
            LuckyElements.of(natal, day, "Your lifelong lucky elements", "Lucky today"),
        )
    }

    @Test
    fun withoutADayTheLifelongOnesAreLabelledLifelong() {
        assertEquals(
            LuckyElements("Your lifelong lucky elements", "green", 5, 3),
            LuckyElements.of(natal, null, "Your lifelong lucky elements", "Lucky today"),
        )
    }

    @Test
    fun noCardWithoutEither() {
        assertNull(LuckyElements.of(null, null, "Your lifelong lucky elements", "Lucky today"))
    }
}
