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
    fun aNameSharedByTwoCitiesListsBoth() {
        val found = labels("अमरावती")
        assertTrue("Amravati, Maharashtra" in found)
        assertTrue("Amaravati, Andhra Pradesh" in found)
    }

    @Test
    fun aTownWithoutANativeNameFindsNothing() {
        assertTrue(labels("ಹಂಪಿ").isEmpty())
    }
}
