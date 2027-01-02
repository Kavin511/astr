package com.astroveda.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Birth places typed in the script of the app's language. */
class NativeCityNamesTest {

    private fun labels(query: String): List<String> = Cities.search(query).map { it.label }

    @Test
    fun kannadaNamesFindTheirCities() {
        assertEquals(listOf("Bengaluru, Karnataka"), labels("ಬೆಂಗಳೂರು"))
        assertEquals(listOf("Mysuru, Karnataka"), labels("ಮೈಸೂರು"))
        assertEquals(listOf("Mysuru, Karnataka"), labels(" ಮೈಸೂ"))
    }

    @Test
    fun everyAppScriptFindsBengaluru() {
        val names = listOf(
            "बेंगलुरु", "বেঙ্গালুরু", "బెంగళూరు", "பெங்களூரு", "બેંગલુરુ",
            "ಬೆಂಗಳೂರು", "ബെംഗളൂരു", "ਬੈਂਗਲੁਰੂ", "ବେଙ୍ଗାଲୁରୁ",
            "बंगळुरू", "बंगळुरु", "बेंगळुरू", "बेंगळुरु", "बैंगलोर", "బెంగుళూరు",
        )
        for (name in names) {
            assertTrue(name, "Bengaluru, Karnataka" in labels(name))
        }
    }

    @Test
    fun majorCitiesAreFoundInNativeScript() {
        assertTrue("Agra, Uttar Pradesh" in labels("आगरा"))
        assertTrue("Ranchi, Jharkhand" in labels("रांची"))
        assertTrue("Thane, Maharashtra" in labels("ठाणे"))
    }

    @Test
    fun teluguNamesFindTheirCities() {
        assertEquals("Guntur, Andhra Pradesh", labels("గుంటూరు").first())
        assertTrue("Nellore, Andhra Pradesh" in labels("నెల్లూరు"))
        assertTrue("Kurnool, Andhra Pradesh" in labels("కర్నూలు"))
        assertTrue("Warangal, Telangana" in labels("వరంగల్"))
        assertTrue("Nizamabad, Telangana" in labels("నిజామాబాద్"))
        assertTrue("Karimnagar, Telangana" in labels("కరీంనగర్"))
        assertTrue("Medak, Telangana" in labels("మెదక్"))
    }

    @Test
    fun aNameSharedByTwoCitiesListsBoth() {
        val found = labels("अमरावती")
        assertTrue("Amravati, Maharashtra" in found)
        assertTrue("Amaravati, Andhra Pradesh" in found)
    }

    @Test
    fun placesAreShownInTheAppLanguage() {
        val lucknow = Cities.search("लखनऊ").first()
        assertEquals("लखनऊ, उत्तर प्रदेश", NativeCityNames.localized(lucknow, AstroSettings.Language.HINDI).label)
        val pune = Cities.search("पुणे").first()
        assertEquals("पुणे, महाराष्ट्र", NativeCityNames.localized(pune, AstroSettings.Language.MARATHI).label)
        val vijayawada = Cities.search("విజయవాడ").first()
        assertEquals("విజయవాడ, ఆంధ్రప్రదేశ్", NativeCityNames.localized(vijayawada, AstroSettings.Language.TELUGU).label)
        val ahmedabad = Cities.search("અમદાવાદ").first()
        assertEquals("અમદાવાદ, ગુજરાત", NativeCityNames.localized(ahmedabad, AstroSettings.Language.GUJARATI).label)
        assertEquals("Lucknow, Uttar Pradesh", NativeCityNames.localized(lucknow, AstroSettings.Language.ENGLISH).label)
        assertEquals("Lucknow, Uttar Pradesh", NativeCityNames.localized(lucknow, AstroSettings.Language.TAMIL).label)
    }

    @Test
    fun aTownWithoutANativeNameFindsNothing() {
        assertTrue(labels("ಹಂಪಿ").isEmpty())
    }
}
