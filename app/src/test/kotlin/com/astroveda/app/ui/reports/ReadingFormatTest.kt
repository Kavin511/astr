package com.astroveda.app.ui.reports

import com.astroveda.app.data.AstroSettings.Language
import org.junit.Assert.assertEquals
import org.junit.Test

class ReadingFormatTest {

    @Test
    fun luckyNumberUsesLatinDigitsInEveryAppLanguage() {
        for (lang in Language.entries) {
            assertEquals(lang.code, "8", ReadingFormat(lang.code).number(8))
        }
    }
}
