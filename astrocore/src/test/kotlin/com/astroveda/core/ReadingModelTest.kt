package com.astroveda.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ReadingModelTest {

    @Test
    fun bandThresholdsMatchThePlan() {
        assertEquals(Band.FAVOURABLE, Band.of(95))
        assertEquals(Band.FAVOURABLE, Band.of(70))
        assertEquals(Band.MIXED, Band.of(69))
        assertEquals(Band.MIXED, Band.of(45))
        assertEquals(Band.CAREFUL, Band.of(44))
        assertEquals(Band.CAREFUL, Band.of(5))
    }

    @Test
    fun areaScoreDerivesItsBandFromTheScore() {
        assertEquals(Band.MIXED, AreaScore(LifeArea.LOVE, 52, why = "Venus in the 7th").band)
        assertEquals(Band.CAREFUL, AreaScore(LifeArea.MONEY, 30, why = "Saturn transits the 2nd").band)
    }

    @Test
    fun newFieldsDefaultSoLegacyReadingsAreUnchanged() {
        val section = Section("Overview", listOf("One.", "Two."))
        assertNull(section.area)
        assertNull(section.score)
        assertNull(section.why)

        val reading = Reading("Today", listOf(section, Section("", listOf("Three."))))
        assertEquals(emptyList<AreaScore>(), reading.scores)
        assertNull(reading.lucky)
        assertEquals(listOf("One.", "Two.", "Three."), reading.paragraphs)
        assertEquals("Overview\n\nOne.\n\nTwo.\n\nThree.", reading.text())
    }

    @Test
    fun scoredSectionsFlattenLikePlainOnes() {
        val plain = Reading("Career", listOf(Section("Career", listOf("Steady growth."))))
        val scored = Reading(
            "Career",
            listOf(Section("Career", listOf("Steady growth."), LifeArea.CAREER, 74, "Jupiter aspects the 10th")),
            scores = listOf(AreaScore(LifeArea.CAREER, 74, why = "Jupiter aspects the 10th")),
            lucky = Lucky("yellow", 3, 4),
        )
        assertEquals(plain.text(), scored.text())
    }
}
