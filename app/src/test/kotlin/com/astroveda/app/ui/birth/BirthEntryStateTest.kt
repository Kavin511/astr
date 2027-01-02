package com.astroveda.app.ui.birth

import androidx.compose.material3.Typography
import androidx.compose.runtime.saveable.SaverScope
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.sp
import com.astroveda.app.data.AstroSettings
import com.astroveda.app.data.City
import com.astroveda.core.BirthInput
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.time.format.DecimalStyle
import java.util.Locale

/**
 * The birth form's state <-> [BirthInput] conversions — the edit-repopulation
 * round-trip and the incomplete/edge cases.
 */
class BirthEntryStateTest {

    private val birth = BirthInput(
        year = 2000, month = 11, day = 5, hour = 1, minute = 12, second = 0,
        tz = "Asia/Kolkata", lat = 11.27275, lon = 77.41074, name = "kavin",
    )

    @Test
    fun seedThenToBirthInputRoundTrips() {
        val state = BirthEntryState().apply { seedFrom(birth, "Gobichettipalayam") }
        assertEquals("kavin", state.name)
        assertEquals(LocalDate.of(2000, 11, 5), state.date)
        assertEquals(LocalTime.of(1, 12), state.time)
        assertEquals("Gobichettipalayam", state.city?.label)
        assertEquals(11.27275, state.city?.lat!!, 1e-9)
        assertEquals("Asia/Kolkata", state.city?.tz)

        val out = state.toBirthInput()!!
        assertEquals(birth.year, out.year)
        assertEquals(birth.month, out.month)
        assertEquals(birth.day, out.day)
        assertEquals(birth.hour, out.hour)
        assertEquals(birth.minute, out.minute)
        assertEquals(birth.tz, out.tz)
        assertEquals(birth.lat, out.lat, 1e-9)
        assertEquals(birth.lon, out.lon, 1e-9)
        assertEquals("kavin", out.name)
    }

    @Test
    fun blankNamePersistsAsChartAndSeedsBackBlank() {
        val out = BirthEntryState().apply { seedFrom(birth.copy(name = ""), null) }.toBirthInput()!!
        assertEquals("Chart", out.name)  // toBirthInput's blank-name fallback
        // ...and seeding a "Chart" record shows the name field blank again.
        assertEquals("", BirthEntryState().apply { seedFrom(birth.copy(name = "Chart"), null) }.name)
    }

    @Test
    fun missingCityLabelFallsBackToCoordinates() {
        val state = BirthEntryState().apply { seedFrom(birth, null) }
        assertTrue("label should show coordinates", state.city!!.label.contains("11.27"))
    }

    @Test
    fun timeUnknownUsesNoon() {
        val state = BirthEntryState().apply {
            seedFrom(birth, "X")
            timeUnknown = true
            time = null
        }
        assertEquals(LocalTime.NOON.hour, state.toBirthInput()!!.hour)
    }

    @Test
    fun datePickerOpensOnEnteredDateElseJanuary1995() {
        assertEquals(
            LocalDate.of(1995, 1, 1).toEpochDay() * 86_400_000L,
            birthPickerMonthMillis(null),
        )
        assertEquals(
            LocalDate.of(2000, 11, 5).toEpochDay() * 86_400_000L,
            birthPickerMonthMillis(LocalDate.of(2000, 11, 5)),
        )
    }

    @Test
    fun datePickerReadsTypedAsciiDigitsInEveryLanguage() {
        val systems = AstroSettings.Language.entries.flatMap {
            listOf("${it.code}-IN", "${it.code}-IN-u-nu-deva")
        } + "bn-BD-u-nu-beng"
        for (tag in systems) {
            val locale = birthPickerLocale(Locale.forLanguageTag(tag))
            val format = DateTimeFormatter.ofPattern("ddMMyyyy", locale)
                .withDecimalStyle(DecimalStyle.of(locale))
            assertEquals(tag, LocalDate.of(1962, 8, 14), LocalDate.parse("14081962", format))
            assertThrows(tag, DateTimeParseException::class.java) { LocalDate.parse("32131962", format) }
        }
    }

    @Test
    fun timePickerTextNeverOutgrowsItsBoxes() {
        for ((system, shown) in listOf(0.85f to 0.85f, 1f to 1f, 1.3f to 1f, 2f to 1f)) {
            val density = timePickerDensity(Density(2f, system))
            assertEquals(shown, density.fontScale, 0f)
            assertEquals(2f, density.density, 0f)
        }
    }

    @Test
    fun timePickerDigitsAreNotTightened() {
        val app = Typography(displayLarge = TextStyle(fontSize = 48.sp, letterSpacing = (-0.5).sp))
        val shown = timePickerTypography(app)
        assertEquals(0.sp, shown.displayLarge.letterSpacing)
        assertEquals(48.sp, shown.displayLarge.fontSize)
        assertEquals(app.displayMedium, shown.displayMedium)
    }

    private fun saveAndRestore(state: BirthEntryState): BirthEntryState {
        val saved = with(BirthEntryStateSaver) { SaverScope { true }.save(state) }!!
        return BirthEntryStateSaver.restore(saved)!!
    }

    @Test
    fun filledFormSurvivesSaveAndRestore() {
        val state = BirthEntryState().apply {
            name = "Priya"
            date = LocalDate.of(1995, 1, 11)
            timeUnknown = true
            city = City("Chennai", 13.08, 80.27, "Asia/Kolkata", "Tamil Nadu")
        }
        val out = saveAndRestore(state)
        assertEquals("Priya", out.name)
        assertEquals(LocalDate.of(1995, 1, 11), out.date)
        assertNull(out.time)
        assertTrue(out.timeUnknown)
        assertEquals(state.city, out.city)
    }

    @Test
    fun partlyFilledFormKeepsEnteredTimeAndEmptyFields() {
        val out = saveAndRestore(BirthEntryState().apply { time = LocalTime.of(23, 45) })
        assertEquals(LocalTime.of(23, 45), out.time)
        assertNull(out.date)
        assertNull(out.city)
    }

    @Test
    fun incompleteStateYieldsNull() {
        assertNull("no date/city -> null", BirthEntryState().toBirthInput())
    }
}
