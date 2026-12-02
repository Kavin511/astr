package com.astroveda.core

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Every bride/groom Moon nakshatra–sign pair against the independent engine/kundli/porutham.py. */
class PoruthamGoldenTest {

    @Test
    fun everyPairMatchesReference() {
        val rows = Json.parseToJsonElement(javaClass.getResource("/golden/porutham.json")!!.readText()).jsonArray
        assertEquals(1296, rows.size)
        val code = mapOf(PoruthamGrade.MATCH to "M", PoruthamGrade.PARTIAL to "P", PoruthamGrade.NO to "N")
        val bad = mutableListOf<String>()
        for (r in rows) {
            val o = r.jsonObject
            fun i(k: String) = o[k]!!.jsonPrimitive.int
            val got = PoruthamMatch.compute(i("bn"), i("bs"), i("gn"), i("gs"))
            val want = o["r"]!!.jsonArray.map { it.jsonPrimitive.content }
            Porutham.entries.forEachIndexed { k, p ->
                if (code[got.grades[p]] != want[k]) bad += "${p.name} bride ${i("bn")}/${i("bs")} groom ${i("gn")}/${i("gs")}: ${got.grades[p]} vs ${want[k]}"
            }
            assertEquals(o["bride_rajju"]!!.jsonPrimitive.content.uppercase(), got.brideRajju.name)
            assertEquals(o["groom_rajju"]!!.jsonPrimitive.content.uppercase(), got.groomRajju.name)
        }
        assertTrue("${bad.size} mismatches, e.g. ${bad.take(8)}", bad.isEmpty())
    }

    @Test
    fun rajjuOrVedhaFailingBlocks() {
        val r = PoruthamMatch.compute(brideNak = 3, brideSign = 1, groomNak = 14, groomSign = 6)
        assertEquals(PoruthamGrade.NO, r.grades[Porutham.VEDHA])
        assertTrue(r.blocked)
        assertEquals(3, r.matches)
        assertEquals(2, r.partials)
    }
}
