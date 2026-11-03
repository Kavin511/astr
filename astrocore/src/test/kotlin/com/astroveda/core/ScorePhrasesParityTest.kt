package com.astroveda.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Every [ScorePhrases] pack must translate every key the English pack has,
 * with the same `{placeholder}` set, and never glue a suffix onto a slot.
 */
class ScorePhrasesParityTest {

    private val languages = listOf("hi", "bn", "te", "mr", "ta", "gu", "kn", "ml", "pa", "or")
    private val placeholder = Regex("""\{[A-Za-z_][A-Za-z0-9_]*\}""")
    private val gluedSuffix = Regex("""\{[A-Za-z_][A-Za-z0-9_]*\}[\p{L}\p{M}]""")

    /** Flattens a pack into path -> text leaves, walking every property, map and nested map. */
    private fun leaves(pack: ScorePhrases): Map<String, String> {
        val out = linkedMapOf<String, String>()
        fun walk(path: String, value: Any?) {
            when (value) {
                is String -> out[path] = value
                is Map<*, *> -> value.forEach { (k, v) -> walk("$path[$k]", v) }
                else -> error("unexpected leaf at $path: $value")
            }
        }
        ScorePhrases::class.java.declaredFields
            .filterNot { java.lang.reflect.Modifier.isStatic(it.modifiers) }
            .forEach { field ->
                field.isAccessible = true
                walk(field.name, field.get(pack))
            }
        return out
    }

    private fun slots(text: String) = placeholder.findAll(text).map { it.value }.toSet()

    @Test
    fun englishCoversEveryAreaBandAndFactorKind() {
        val en = EN_SCORE_PHRASES
        assertEquals(LifeArea.entries.toSet(), en.areaHeading.keys)
        assertEquals(LifeArea.entries.toSet(), en.bandLine.keys)
        en.bandLine.values.forEach { assertEquals(Band.entries.toSet(), it.keys) }
        assertEquals(FactorKind.entries.toSet(), en.why.keys)
    }

    @Test
    fun everyLanguageResolvesToItsOwnPack() {
        for (lang in languages) assertNotSame("$lang falls back to English", EN_SCORE_PHRASES, scorePhrasesFor(lang))
        assertTrue(scorePhrasesFor("xx") === EN_SCORE_PHRASES)
        assertTrue(scorePhrasesFor("TA") === TA_SCORE_PHRASES)
    }

    @Test
    fun everyPackMatchesEnglishKeysAndPlaceholders() {
        val en = leaves(EN_SCORE_PHRASES)
        val problems = mutableListOf<String>()
        for (lang in languages) {
            val tr = leaves(scorePhrasesFor(lang))
            if (tr.keys != en.keys) problems += "$lang keys differ: missing ${en.keys - tr.keys}, extra ${tr.keys - en.keys}"
            for ((path, enText) in en) {
                val text = tr[path] ?: continue
                if (text.isBlank()) problems += "$lang $path is blank"
                if (text == enText) problems += "$lang $path is still English"
                if (slots(text) != slots(enText)) problems += "$lang $path placeholders ${slots(text)} != ${slots(enText)}"
                if (gluedSuffix.containsMatchIn(text)) problems += "$lang $path glues a suffix to a placeholder: $text"
            }
        }
        assertTrue(problems.joinToString("\n"), problems.isEmpty())
    }

    @Test
    fun englishWhyTemplatesUseOrdExactlyForHouseBasedKinds() {
        val houseBased = setOf(
            FactorKind.TRANSIT_GOOD, FactorKind.TRANSIT_HARD,
            FactorKind.LORD_STRONG, FactorKind.LORD_WEAK, FactorKind.LORD_WELL_PLACED, FactorKind.LORD_DUSTHANA,
            FactorKind.BENEFIC_ASPECT, FactorKind.MALEFIC_ASPECT,
        )
        for ((kind, template) in EN_SCORE_PHRASES.why) {
            val expected = if (kind in houseBased) setOf("{planet}", "{ord}") else setOf("{planet}")
            assertEquals("placeholders of $kind", expected, slots(template))
        }
        assertEquals(setOf("{planet}", "{ord}", "{area}"), slots(EN_SCORE_PHRASES.driverAlso))
        assertEquals(setOf("{rem}"), slots(EN_SCORE_PHRASES.practice))
        assertTrue(slots(EN_SCORE_PHRASES.whyBalanced).isEmpty())
    }
}
