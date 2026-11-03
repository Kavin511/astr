package com.astroveda.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * NatalAttributes / PlanetRelations expose the Guna Milan tables. Pinned two
 * ways: against the classical tables written out independently here, and
 * against what [GunaMilan.compute] itself reports, for every nakshatra/sign.
 */
class NatalAttributesTest {

    private val G = Gana.DEVA
    private val M = Gana.MANUSHYA
    private val R = Gana.RAKSHASA

    private val classicalGana = listOf(
        G, M, R, M, G, M, G, G, R, R, M, M, G, R,
        G, R, G, R, R, M, M, G, R, R, M, M, G,
    )

    private val classicalYoni = listOf(
        Yoni.HORSE, Yoni.ELEPHANT, Yoni.SHEEP, Yoni.SERPENT, Yoni.SERPENT, Yoni.DOG,
        Yoni.CAT, Yoni.SHEEP, Yoni.CAT, Yoni.RAT, Yoni.RAT, Yoni.COW, Yoni.BUFFALO,
        Yoni.TIGER, Yoni.BUFFALO, Yoni.TIGER, Yoni.DEER, Yoni.DEER, Yoni.DOG,
        Yoni.MONKEY, Yoni.MONGOOSE, Yoni.MONKEY, Yoni.LION, Yoni.HORSE, Yoni.LION,
        Yoni.COW, Yoni.ELEPHANT,
    )

    private val aadi = setOf(0, 5, 6, 11, 12, 17, 18, 23, 24)
    private val madhya = setOf(1, 4, 7, 10, 13, 16, 19, 22, 25)

    private val F = Relation.FRIEND
    private val N = Relation.NEUTRAL
    private val E = Relation.ENEMY
    private val classicalPlanets = listOf("Sun", "Moon", "Mars", "Mercury", "Jupiter", "Venus", "Saturn")
    private val classicalRelations = listOf(
        listOf(F, F, F, N, F, E, E),
        listOf(F, F, N, F, N, N, N),
        listOf(F, F, F, E, F, N, N),
        listOf(F, E, N, F, N, F, N),
        listOf(F, F, F, E, F, E, N),
        listOf(E, E, N, F, N, F, F),
        listOf(E, E, E, F, N, F, F),
    )

    private fun koota(groomSign: Int, groomNak: Int, brideSign: Int, brideNak: Int, name: String): String =
        GunaMilan.compute(groomSign, groomNak, 1, brideSign, brideNak, 1)
            .kootas.first { it.name == name }.detail

    private fun Enum<*>.title(): String = name.lowercase().replaceFirstChar { it.uppercase() }

    @Test
    fun ganaYoniNadiMatchClassicalTables() {
        for (n in 0..26) {
            assertEquals("gana $n", classicalGana[n], NatalAttributes.gana(n))
            assertEquals("yoni $n", classicalYoni[n], NatalAttributes.yoni(n))
            val nadi = when (n) {
                in aadi -> Nadi.AADI
                in madhya -> Nadi.MADHYA
                else -> Nadi.ANTYA
            }
            assertEquals("nadi $n", nadi, NatalAttributes.nadi(n))
        }
    }

    @Test
    fun varnaFollowsTheMoonSignElementTriplicity() {
        val expected = listOf(
            Varna.KSHATRIYA, Varna.VAISHYA, Varna.SHUDRA, Varna.BRAHMIN,
            Varna.KSHATRIYA, Varna.VAISHYA, Varna.SHUDRA, Varna.BRAHMIN,
            Varna.KSHATRIYA, Varna.VAISHYA, Varna.SHUDRA, Varna.BRAHMIN,
        )
        assertEquals(expected, (0..11).map(NatalAttributes::varna))
    }

    @Test
    fun attributesAgreeWithWhatGunaMilanScores() {
        for (n in 0..26) {
            assertEquals(
                "${NatalAttributes.gana(n).title()} / ${NatalAttributes.gana(0).title()}",
                koota(0, n, 0, 0, "Gana"),
            )
            assertEquals(
                "${NatalAttributes.yoni(n).title()} / ${NatalAttributes.yoni(0).title()}",
                koota(0, n, 0, 0, "Yoni"),
            )
            val nadiDetail = koota(0, n, 0, 0, "Nadi")
            assertTrue(
                "nadi $n: $nadiDetail",
                nadiDetail.startsWith("${NatalAttributes.nadi(n).title()} / ${NatalAttributes.nadi(0).title()}"),
            )
        }
        for (sign in 0..11) {
            assertEquals(
                "groom rank ${NatalAttributes.varna(sign).ordinal + 1} vs bride rank ${NatalAttributes.varna(0).ordinal + 1}",
                koota(sign, 0, 0, 0, "Varna"),
            )
        }
    }

    @Test
    fun relationsMatchNaisargikaFriendship() {
        for ((i, a) in classicalPlanets.withIndex()) {
            for ((j, b) in classicalPlanets.withIndex()) {
                assertEquals("$a -> $b", classicalRelations[i][j], PlanetRelations.relation(a, b))
            }
        }
        assertEquals(Relation.FRIEND, PlanetRelations.relation("Moon", "Mercury"))
        assertEquals(Relation.ENEMY, PlanetRelations.relation("Mercury", "Moon"))
    }

    @Test
    fun relationsAgreeWithGrahaMaitri() {
        val detail = Regex("""lords (\w+)\(([FNE])\) / (\w+)\(([FNE])\)""")
        val letter = mapOf(Relation.FRIEND to "F", Relation.NEUTRAL to "N", Relation.ENEMY to "E")
        for (g in 0..11) {
            for (b in 0..11) {
                val m = detail.matchEntire(koota(g, 0, b, 0, "Graha Maitri"))!!.groupValues
                val gl = ChartInsights.signLord(g)
                val bl = ChartInsights.signLord(b)
                assertEquals(listOf(gl, bl), listOf(m[1], m[3]))
                assertEquals("$gl -> $bl", m[2], letter.getValue(PlanetRelations.relation(gl, bl)))
                assertEquals("$bl -> $gl", m[4], letter.getValue(PlanetRelations.relation(bl, gl)))
            }
        }
    }
}
