package com.astroveda.app.data

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test

/** [ReadingTopic.title] and [ReadingTopic.blurb] follow the app language. */
class ReadingTopicLocalizationTest {

    @After
    fun restoreEnglish() {
        AstroSettings.language = AstroSettings.Language.ENGLISH
    }

    @Test
    fun titlesAndBlurbsFollowTheAppLanguage() {
        assertEquals("Mangal Dosha", ReadingTopic.MANGAL_DOSHA.title)
        assertEquals("What the stars have in store for you right now.", ReadingTopic.TODAY.blurb)

        AstroSettings.language = AstroSettings.Language.TAMIL
        assertEquals("செவ்வாய் தோஷம்", ReadingTopic.MANGAL_DOSHA.title)
        assertEquals("ஏழரைச் சனி", ReadingTopic.SADE_SATI.title)

        AstroSettings.language = AstroSettings.Language.HINDI
        assertEquals("साढ़ेसाती", ReadingTopic.SADE_SATI.title)
    }

    @Test
    fun everyTopicHasADistinctTitleInEveryLanguage() {
        for (lang in AstroSettings.Language.entries) {
            val t = ReadingTopicText.forLanguage(lang)
            assertEquals(lang.name, ReadingTopic.entries.toSet(), t.titles.keys)
            assertEquals(lang.name, ReadingTopic.entries.size, t.titles.values.toSet().size)
            assertEquals(lang.name, ReadingTopic.entries.size, t.blurbs.values.toSet().size)
        }
    }
}
