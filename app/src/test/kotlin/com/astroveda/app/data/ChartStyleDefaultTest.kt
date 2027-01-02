package com.astroveda.app.data

import com.astroveda.app.data.AstroSettings.ChartStyle
import com.astroveda.app.data.AstroSettings.Language
import org.junit.Assert.assertEquals
import org.junit.Test

class ChartStyleDefaultTest {

    @Test
    fun chartStyleFollowsTheLanguageUntilTheUserPicksOne() {
        val south = setOf(Language.TAMIL, Language.TELUGU, Language.KANNADA, Language.MALAYALAM)
        Language.entries.forEach { language ->
            AstroSettings.language = language
            val expected = if (language in south) ChartStyle.SOUTH else ChartStyle.NORTH
            assertEquals(language.name, expected, AstroSettings.chartStyle)
        }

        AstroSettings.chartStyle = ChartStyle.NORTH
        AstroSettings.language = Language.MALAYALAM
        assertEquals(ChartStyle.NORTH, AstroSettings.chartStyle)

        AstroSettings.language = Language.ENGLISH
    }
}
