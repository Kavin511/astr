package com.astroveda.core

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.double
import kotlinx.serialization.json.int
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Validates the Kotlin Guna Milan port against the golden matches from the
 * Python reference. Feeds the golden moon positions + mars houses into
 * [GunaMilan.compute] and asserts every koota score, the total, and the manglik
 * flags match exactly — including the lookup-matrix kootas (Vashya, Yoni, Graha
 * Maitri, Gana), where a table typo would surface immediately.
 */
class GunaMilanGoldenTest {

    private fun loadMatches() =
        Json.parseToJsonElement(
            javaClass.getResource("/golden/matches.json")!!.readText()
        ).jsonArray

    @Test
    fun matchmakingMatchesReference() {
        val matches = loadMatches()
        assertEquals(3, matches.size)

        for (mEl in matches) {
            val m = mEl.jsonObject
            val gMoon = m["groom_moon"]!!.jsonObject
            val bMoon = m["bride_moon"]!!.jsonObject

            val result = GunaMilan.compute(
                groomMoonSign = gMoon["sign_index"]!!.jsonPrimitive.int,
                groomMoonNak = gMoon["nakshatra_index"]!!.jsonPrimitive.int,
                groomMarsHouse = m["groom_mars_house"]!!.jsonPrimitive.int,
                brideMoonSign = bMoon["sign_index"]!!.jsonPrimitive.int,
                brideMoonNak = bMoon["nakshatra_index"]!!.jsonPrimitive.int,
                brideMarsHouse = m["bride_mars_house"]!!.jsonPrimitive.int,
            )

            val expected = m["result"]!!.jsonObject
            val label = "${m["groom"]!!.jsonPrimitive.content} x ${m["bride"]!!.jsonPrimitive.content}"

            // Per-koota scores
            val expKootas = expected["kootas"]!!.jsonArray
                .associate { it.jsonObject["name"]!!.jsonPrimitive.content to it.jsonObject["score"]!!.jsonPrimitive.double }
            for (k in result.kootas) {
                assertEquals("$label — ${k.name}", expKootas.getValue(k.name), k.score, 1e-9)
            }

            assertEquals("$label — total", expected["total"]!!.jsonPrimitive.double, result.total, 1e-9)

            val expMangal = expected["mangal"]!!.jsonObject
            assertEquals("$label — groom_manglik",
                expMangal["groom_manglik"]!!.jsonPrimitive.boolean, result.mangal.groomManglik)
            assertEquals("$label — bride_manglik",
                expMangal["bride_manglik"]!!.jsonPrimitive.boolean, result.mangal.brideManglik)
        }
    }
}
