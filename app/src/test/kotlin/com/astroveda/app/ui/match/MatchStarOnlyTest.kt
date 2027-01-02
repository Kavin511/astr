package com.astroveda.app.ui.match

import com.astroveda.app.data.Astro
import com.astroveda.app.data.AstroSettings
import com.astroveda.core.BirthInput
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Star-and-rasi-only matching must give the same poruthams as full birth details for the same Moons. */
class MatchStarOnlyTest {

    private fun birth(year: Int, month: Int, day: Int, hour: Int) =
        BirthInput(year, month, day, hour, 0, 0, "Asia/Kolkata", 13.08, 80.27, "T")

    private val pairs = listOf(
        birth(1990, 1, 1, 12) to birth(1994, 6, 15, 4),
        birth(1998, 3, 9, 22) to birth(2000, 11, 5, 1),
        birth(2003, 8, 30, 17) to birth(1985, 12, 25, 9),
    )

    private fun star(input: BirthInput): MatchSide.Star {
        val moon = Astro.engine(AstroSettings.chartConfig()).computeChart(input).planet("Moon")
        return MatchSide.Star(moon.nakshatraIndex, moon.signIndex)
    }

    @Test
    fun starOnlySidesGiveTheSamePoruthamAsFullBirthDetails() {
        var differingStars = false
        for ((groomBirth, brideBirth) in pairs) {
            val groomStar = star(groomBirth)
            val brideStar = star(brideBirth)
            if (groomStar.nakshatra != brideStar.nakshatra) differingStars = true

            val full = MatchViewModel()
            full.match(MatchSide.Birth(groomBirth), MatchSide.Birth(brideBirth))
            val expected = full.porutham
            assertNotNull(expected)
            assertNotNull(full.result)
            assertTrue(!full.starOnly)

            val mixes = listOf(
                MatchSide.Star(groomStar.nakshatra, groomStar.sign) to MatchSide.Star(brideStar.nakshatra, brideStar.sign),
                MatchSide.Birth(groomBirth) to brideStar,
                groomStar to MatchSide.Birth(brideBirth),
            )
            for ((groom, bride) in mixes) {
                val vm = MatchViewModel()
                vm.match(groom, bride)
                assertEquals(expected, vm.porutham)
                assertTrue(vm.starOnly)
                assertNull(vm.result)
            }
        }
        assertTrue(differingStars)
    }
}
