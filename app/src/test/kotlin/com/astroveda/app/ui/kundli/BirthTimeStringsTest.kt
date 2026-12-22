package com.astroveda.app.ui.kundli

import com.astroveda.app.ui.l10n.L10nAssert
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BirthTimeStringsTest {

    @Test
    fun everyLanguageIsComplete() {
        L10nAssert.assertComplete(BirthTimeText)
    }

    @Test
    fun savedPersonIsNamedInsteadOfYou() {
        val en = BirthTimeText.en.forPerson("Priya")
        assertEquals("Check Priya's birth time", en.title)
        listOf(en.lagnaEarlier, en.lagnaLater, en.moonEarlier, en.moonLater).forEach {
            assertTrue(it, it.contains("Priya's") && !it.contains("your", ignoreCase = true))
        }
        BirthTimeText.byLang.values.forEach { table ->
            val named = table.forPerson("Priya")
            listOf(named.title, named.lagnaEarlier, named.lagnaLater, named.moonEarlier, named.moonLater).forEach {
                assertTrue(it, it.contains("Priya") && !it.contains("{name}"))
            }
        }
    }

    @Test
    fun viewingMeKeepsTheNote() {
        assertEquals(BirthTimeText.en, BirthTimeText.en.forPerson(null))
    }
}
