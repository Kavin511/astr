package com.astroveda.app.data.ask

import com.astroveda.app.ui.ask.AskText
import com.astroveda.app.ui.ask.EN_QUESTIONS
import com.astroveda.app.data.AstroSettings
import com.astroveda.core.AreaScore
import com.astroveda.core.BirthInput
import com.astroveda.core.ChartConfig
import com.astroveda.core.KundliEngine
import com.astroveda.core.LifeArea
import com.astroveda.core.SwissEphemeris
import com.astroveda.core.VedicInterpreter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

/** What leaves the phone for each Ask question: chart facts only, never identifiers. */
class AskFactsTest {

    private val birth = BirthInput(1992, 8, 12, 6, 45, 0, "Asia/Kolkata", 9.9252, 78.1198, "Ravi Kumar")
    private val chart = KundliEngine(SwissEphemeris(ChartConfig())).computeChart(birth)
    private val now: Instant = Instant.parse("2026-11-15T06:00:00Z")
    private val transit = VedicInterpreter.TransitContext(
        saturnSignIndex = 11, jupiterSignIndex = 3, sunSignIndex = 7, moonSignIndex = 9, rahuSignIndex = 10,
    )
    private val ctx = AskContext(
        chart, now, transit,
        todayScores = listOf(AreaScore(LifeArea.OVERALL, 64, why = "SECRET-TODAY-REASON")),
        monthScores = LifeArea.entries.map { AreaScore(it, 55, why = "SECRET-MONTH-REASON-$it") },
    )

    private val requests = AskCatalog.QUESTIONS.associateWith {
        AskPrompt.userTurn(EN_QUESTIONS.getValue(it.id), AskFacts.build(ctx, it), "")
    }

    @Test
    fun noRequestCarriesNameBirthDateTimeOrPlace() {
        val forbidden = listOf(
            "Ravi", "Kumar", "1992", "12 Aug", "08-12", "12/08", "6:45", "06:45", "Madurai",
            "9.92", "78.11", "Asia/Kolkata",
        )
        requests.forEach { (q, text) ->
            forbidden.forEach { assertFalse("${q.id} leaks '$it'", text.contains(it)) }
        }
    }

    @Test
    fun scoreReasonsNeverLeaveSoAskCannotGiveAwayLockedReadings() {
        requests.values.forEach { assertFalse(it.contains("SECRET-")) }
    }

    @Test
    fun dashaDatesAreYearsOnly() {
        val text = requests.values.joinToString("\n")
        assertFalse(Regex("""\d{4}-\d{2}""").containsMatchIn(text))
        assertTrue(text.contains("mahadasha until "))
    }

    @Test
    fun everyQuestionCarriesTheBasicsAndItsOwnFacts() {
        val career = requests.getValue(AskCatalog.find("career_year")!!)
        assertTrue(career.contains("Ascendant (lagna):"))
        assertTrue(career.contains("House 10 (career"))
        assertTrue(career.contains("Saturn now transits"))
        assertTrue(career.contains("This month's career outlook: mixed."))
        val dasha = requests.getValue(AskCatalog.find("dasha_now")!!)
        assertFalse(dasha.contains("House 10"))
    }

    @Test
    fun everyTopicHasQuestionsAndEveryLanguageHasEveryText() {
        AskTopic.entries.forEach { assertTrue(it.name, AskCatalog.forTopic(it).isNotEmpty()) }
        assertEquals(AskCatalog.QUESTIONS.map { it.id }.toSet(), EN_QUESTIONS.keys)
        AstroSettings.Language.entries.forEach { lang ->
            val t = AskText.forLanguage(lang)
            assertEquals(lang.name, EN_QUESTIONS.keys, t.questions.keys)
            assertEquals(lang.name, AskTopic.entries.toSet(), t.topics.keys)
            if (lang != AstroSettings.Language.ENGLISH) {
                EN_QUESTIONS.forEach { (id, en) -> assertFalse("${lang.name} $id untranslated", t.questions[id] == en) }
            }
        }
    }
}
