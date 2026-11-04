package com.astroveda.core

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * [KootaFacts] and [MatchBand] carry the same information as the English
 * detail and verdict strings, so a localized display says exactly what the
 * engine scored.
 */
class GunaMilanFactsTest {

    private fun match(gSign: Int, gNak: Int, bSign: Int, bNak: Int) =
        GunaMilan.compute(gSign, gNak, 1, bSign, bNak, 1)

    private fun Enum<*>.title(): String = name.lowercase().replaceFirstChar { it.uppercase() }

    private val relationLetter = mapOf(Relation.FRIEND to "F", Relation.NEUTRAL to "N", Relation.ENEMY to "E")

    private fun englishDetail(facts: KootaFacts): String = when (facts) {
        is KootaFacts.Varnas -> "groom rank ${facts.groom.ordinal + 1} vs bride rank ${facts.bride.ordinal + 1}"
        is KootaFacts.Vashyas -> "groups ${facts.groom.ordinal}/${facts.bride.ordinal}"
        is KootaFacts.Taras -> "nakshatra count both ways"
        is KootaFacts.Yonis -> "${facts.groom.title()} / ${facts.bride.title()}"
        is KootaFacts.Maitri ->
            "lords ${facts.groomLord}(${relationLetter.getValue(facts.groomView)}) / " +
                "${facts.brideLord}(${relationLetter.getValue(facts.brideView)})"
        is KootaFacts.Ganas -> "${facts.groom.title()} / ${facts.bride.title()}"
        is KootaFacts.Bhakoot ->
            (if (facts.dosha) "dosha" else "compatible") + " (axis ${facts.brideFromGroom}-${facts.groomFromBride})"
        is KootaFacts.Nadis -> "${facts.groom.title()} / ${facts.bride.title()}" + (if (facts.dosha) " — Nadi dosha" else "")
    }

    @Test
    fun factsRebuildEveryEnglishDetail() {
        for (gSign in 0..11) for (bSign in 0..11) for (gNak in listOf(0, 4, 13, 22, 26)) for (bNak in listOf(1, 8, 13, 18)) {
            for (k in match(gSign, gNak, bSign, bNak).kootas) {
                assertEquals("${k.name} $gSign/$gNak x $bSign/$bNak", k.detail, englishDetail(k.facts))
            }
        }
    }

    @Test
    fun doshaFlagsMatchZeroScores() {
        for (gNak in 0..26) for (bNak in 0..26) {
            val kootas = match(gNak % 12, gNak, (bNak * 5) % 12, bNak).kootas.associateBy { it.name }
            val nadi = kootas.getValue("Nadi")
            assertEquals((nadi.facts as KootaFacts.Nadis).dosha, nadi.score == 0.0)
            val bhakoot = kootas.getValue("Bhakoot")
            assertEquals((bhakoot.facts as KootaFacts.Bhakoot).dosha, bhakoot.score == 0.0)
            val tara = kootas.getValue("Tara").facts as KootaFacts.Taras
            val auspicious = listOf(tara.groomToBrideAuspicious, tara.brideToGroomAuspicious).count { it }
            assertEquals(auspicious * 1.5, kootas.getValue("Tara").score, 1e-9)
        }
    }

    @Test
    fun goldenMatchesHaveTheExpectedFacts() {
        val m1 = GunaMilan.compute(10, 22, 9, 8, 18, 10)
        assertEquals(MatchBand.GOOD, m1.band)
        val f1 = m1.kootas.associate { it.name to it.facts }
        assertEquals(KootaFacts.Varnas(Varna.SHUDRA, Varna.KSHATRIYA), f1["Varna"])
        assertEquals(KootaFacts.Vashyas(Vashya.MANAV, Vashya.MANAV), f1["Vashya"])
        assertEquals(KootaFacts.Yonis(Yoni.LION, Yoni.DOG), f1["Yoni"])
        assertEquals(KootaFacts.Maitri("Saturn", "Jupiter", Relation.NEUTRAL, Relation.NEUTRAL), f1["Graha Maitri"])
        assertEquals(KootaFacts.Ganas(Gana.RAKSHASA, Gana.RAKSHASA), f1["Gana"])
        assertEquals(KootaFacts.Bhakoot(11, 3, dosha = false), f1["Bhakoot"])
        assertEquals(KootaFacts.Nadis(Nadi.MADHYA, Nadi.AADI, dosha = false), f1["Nadi"])

        val m2 = GunaMilan.compute(1, 2, 3, 6, 13, 12)
        assertEquals(MatchBand.AVERAGE, m2.band)
        assertEquals(KootaFacts.Bhakoot(6, 8, dosha = true), m2.kootas.first { it.name == "Bhakoot" }.facts)
    }

    @Test
    fun bandAgreesWithTheVerdictText() {
        val verdictByBand = mutableMapOf<MatchBand, MutableSet<String>>()
        for (gSign in 0..11) for (bSign in 0..11) for (gNak in 0..26 step 3) for (bNak in 0..26 step 4) {
            val m = match(gSign, gNak, bSign, bNak)
            val expected = when {
                m.total < 18 -> MatchBand.NOT_RECOMMENDED
                m.total < 25 -> MatchBand.AVERAGE
                m.total < 32 -> MatchBand.GOOD
                else -> MatchBand.EXCELLENT
            }
            assertEquals("total ${m.total}", expected, m.band)
            verdictByBand.getOrPut(m.band) { mutableSetOf() } += m.verdict
        }
        assertEquals(MatchBand.entries.toSet(), verdictByBand.keys)
        verdictByBand.values.forEach { assertEquals(1, it.size) }
    }
}
