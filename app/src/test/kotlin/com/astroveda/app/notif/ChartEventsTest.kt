package com.astroveda.app.notif

import com.astroveda.app.ui.l10n.L10nAssert
import com.astroveda.app.ui.planner.PlannerText
import com.astroveda.app.ui.today.TodayText
import com.astroveda.core.GoalKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

/** Which weekly timing alert is announced, and the planner and alert copy in every language. */
class ChartEventsTest {

    private val today = LocalDate.of(2027, 1, 20)
    private fun goal(name: String, date: String) = ChartEvent.GoalWindow(name, LocalDate.parse(date))

    @Test
    fun soonestGoalWindowWinsOverMercury() {
        val e = pickEvent(today, listOf(goal("B", "2027-01-26"), goal("A", "2027-01-25")), LocalDate.parse("2027-01-22"))
        assertEquals(goal("A", "2027-01-25"), e)
    }

    @Test
    fun mercuryIsAnnouncedWhenNoGoalWindowOpensThisWeek() {
        val e = pickEvent(today, listOf(goal("A", "2027-03-01")), LocalDate.parse("2027-01-27"))
        assertEquals(ChartEvent.MercuryRetrograde(LocalDate.parse("2027-01-27")), e)
    }

    @Test
    fun nothingOutsideTheWeekOrAlreadyStarted() {
        assertNull(pickEvent(today, listOf(goal("A", "2027-01-20"), goal("B", "2027-01-28")), LocalDate.parse("2027-01-19")))
    }

    @Test
    fun copyIsCompleteInEveryLanguage() {
        L10nAssert.assertComplete(ChartEventText, PlannerText, TodayText)
        for (t in listOf(PlannerText.en) + PlannerText.byLang.values) {
            assertEquals(GoalKind.entries.size, t.goalNames.size)
            assertEquals(GoalKind.entries.size, t.steps.size)
            assertEquals(PlannerText.en.steps.map { it.size }, t.steps.map { it.size })
        }
    }
}
