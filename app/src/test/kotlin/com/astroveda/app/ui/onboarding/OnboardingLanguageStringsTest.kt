package com.astroveda.app.ui.onboarding

import com.astroveda.app.data.AstroSettings.Language
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class OnboardingLanguageStringsTest {

    @Test
    fun marathiDeviceShowsMarathiHeadingAndPrompt() {
        val lang = pickerLanguage(Language.ENGLISH, "mr")
        assertEquals(Language.MARATHI, lang)
        val text = OnboardingLanguageText.forLanguage(lang)
        assertEquals("तुमची भाषा निवडा", text.choosePrompt)
        assertNotEquals("Welcome to JeeveAstro", text.welcome)
    }

    @Test
    fun savedNonEnglishLanguageWinsOverDevice() {
        assertEquals(Language.GUJARATI, pickerLanguage(Language.GUJARATI, "en"))
    }

    @Test
    fun unknownDeviceLanguageStaysEnglish() {
        assertEquals(Language.ENGLISH, pickerLanguage(Language.ENGLISH, "fr"))
        assertEquals(Language.ENGLISH, pickerLanguage(Language.ENGLISH, null))
    }

    @Test
    fun everyLanguageHasItsOwnHeading() {
        Language.entries.filter { it != Language.ENGLISH }.forEach {
            assertNotEquals(it.name, OnboardingLanguageText.forLanguage(Language.ENGLISH).welcome, OnboardingLanguageText.forLanguage(it).welcome)
        }
    }
}
