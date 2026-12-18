package com.astroveda.app.ui.kundli.pdf

import com.astroveda.app.data.AstroSettings.Language
import com.astroveda.core.Ayanamsa
import com.astroveda.core.BirthInput
import com.astroveda.core.Chart
import com.astroveda.core.ChartConfig
import com.astroveda.core.KundliEngine
import com.astroveda.core.SwissEphemeris
import com.astroveda.core.VedicInterpreter
import com.astroveda.core.VimshottariDasha
import com.astroveda.core.Yogas
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.OffsetDateTime

/**
 * The Kundli PDF content for a known chart: 5 Nov 2000, 01:12 IST, Erode
 * (11.27275N 77.41074E) — Leo lagna, Sun debilitated in Libra with Mercury
 * (Budha-Aditya) and a cancelled debilitation (Neecha Bhanga).
 */
class KundliPdfContentTest {

    private val chart: Chart = KundliEngine(SwissEphemeris(ChartConfig())).computeChart(
        BirthInput(
            year = 2000, month = 11, day = 5, hour = 1, minute = 12, second = 0,
            tz = "Asia/Kolkata", lat = 11.272750, lon = 77.410740, name = "Asha",
        ),
    )
    private val now = Instant.parse("2026-11-03T06:00:00Z")
    private val today = LocalDate.of(2026, 11, 3)
    private val en = KundliPdfStrings()

    private fun build(
        lang: Language = Language.ENGLISH,
        source: Chart = chart,
        cityLabel: String? = "Erode, Tamil Nadu",
        at: Instant = now,
    ) = KundliPdfContent.build(source, cityLabel, Ayanamsa.LAHIRI, lang, at, today)

    private fun List<PdfBlock>.tables() = filterIsInstance<PdfBlock.Table>()

    private fun List<PdfBlock>.paragraphsUnder(heading: String): List<String> =
        dropWhile { it != PdfBlock.Heading(heading) }.drop(1)
            .takeWhile { it !is PdfBlock.Heading && it != PdfBlock.PageBreak }
            .filterIsInstance<PdfBlock.Paragraph>().map { it.text }

    @Test
    fun documentRunsFromCoverToDisclaimerWithEachSectionOnAFreshPage() {
        val blocks = build()
        assertEquals(PdfBlock.Brand("JeeveAstro"), blocks.first())
        assertEquals(PdfBlock.Paragraph(en.disclaimer, muted = true), blocks.last())
        assertEquals(
            listOf(
                "Birth chart (Rasi, D1)", "Navamsa chart (D9)", "Planetary positions", "Vimshottari Dasha",
                "Yogas", "Mangal Dosha", "Personality", "Disclaimer",
            ),
            blocks.filterIsInstance<PdfBlock.Heading>().map { it.text },
        )
        assertEquals(listOf(PdfChart.RASI, PdfChart.NAVAMSA), blocks.filterIsInstance<PdfBlock.Image>().map { it.chart })
        val breaks = blocks.indices.filter { blocks[it] == PdfBlock.PageBreak }
        assertEquals(4, breaks.size)
        breaks.forEach { assertTrue("page ${it + 1} opens with a heading", blocks[it + 1] is PdfBlock.Heading) }
    }

    @Test
    fun coverNamesThePersonAndListsTheBirthDetails() {
        val blocks = build()
        assertEquals(PdfBlock.Title(en.docTitle), blocks[1])
        assertEquals(PdfBlock.Subtitle("Asha"), blocks[2])
        val fields = blocks.filterIsInstance<PdfBlock.Fields>().single().rows.toMap()
        assertEquals("Erode, Tamil Nadu", fields[en.fieldPlace])
        assertEquals("11.2728°, 77.4107°", fields[en.fieldCoordinates])
        assertEquals("Asia/Kolkata (UTC+05:30)", fields[en.fieldTimeZone])
        assertEquals(en.wholeSign, fields[en.fieldHouses])
        assertTrue(fields.getValue(en.fieldDate), fields.getValue(en.fieldDate).contains("2000"))
        assertTrue(fields.getValue(en.fieldAyanamsa), fields.getValue(en.fieldAyanamsa).matches(Regex("""Lahiri \(23\.8\d{3}°\)""")))
        assertTrue(blocks.contains(PdfBlock.Paragraph("Generated on 3 November 2026", muted = true)))
    }

    @Test
    fun coverLeavesOutTheDefaultNameAndAMissingPlace() {
        val blocks = build(source = chart.copy(input = chart.input.copy(name = "Chart")), cityLabel = null)
        assertTrue(blocks.none { it is PdfBlock.Subtitle })
        assertFalse(blocks.filterIsInstance<PdfBlock.Fields>().single().rows.toMap().containsKey(en.fieldPlace))
    }

    @Test
    fun planetTableListsLagnaThenTheNinePlanets() {
        val table = build().tables().first()
        assertEquals(listOf("Graha", "Sign", "Degree", "Nakshatra", "Pada", "House", "Retrograde"), table.header)
        assertEquals(table.header.size, table.weights.size)
        assertEquals(10, table.rows.size)
        assertEquals(listOf("Lagna", "Leo"), table.rows[0].take(2))
        assertEquals("1", table.rows[0][5])
        assertEquals("Libra", table.rows.first { it[0] == "Sun" }[1])
        table.rows.forEach { row ->
            assertEquals(7, row.size)
            assertTrue(row[2], row[2].matches(Regex("""\d{1,2}°[0-5]\d′""")))
        }
        chart.planets.forEachIndexed { i, planet ->
            val row = table.rows[i + 1]
            assertEquals(planet.name, row[0])
            assertEquals(planet.pada.toString(), row[4])
            assertEquals(planet.house.toString(), row[5])
            assertEquals(if (planet.retrograde) "Yes" else "", row[6])
        }
    }

    @Test
    fun planetTableIsInTheAppLanguage() {
        val table = build(Language.HINDI).tables().first()
        assertEquals("ग्रह", table.header[0])
        assertEquals(listOf("लग्न", "सिंह"), table.rows[0].take(2))
        assertEquals("तुला", table.rows.first { it[0] == "सूर्य" }[1])
    }

    @Test
    fun dashaTablesCoverTheCycleAndHighlightWhatIsRunning() {
        val dasha = VimshottariDasha.compute(chart, now)
        val current = requireNotNull(dasha.current)
        val (maha, antar) = build().tables().drop(1)

        assertEquals(dasha.mahaDashas.map { it.lord }, maha.rows.map { it[0] })
        assertEquals("the first period starts on the local birth date", "5 Nov 2000", maha.rows[0][1])
        maha.rows.zipWithNext().forEach { (a, b) -> assertEquals("periods are contiguous", a[2], b[1]) }
        assertEquals(setOf(dasha.mahaDashas.indexOf(current.maha)), maha.highlight)

        assertEquals(9, antar.rows.size)
        assertEquals(current.maha.lord, antar.rows[0][0])
        val running = current.antarDashas[antar.highlight.single()]
        assertFalse(now.isBefore(OffsetDateTime.parse(running.startDate).toInstant()))
        assertTrue(now.isBefore(OffsetDateTime.parse(running.endDate).toInstant()))
        assertTrue(build().contains(PdfBlock.SubHeading("Antardashas of ${current.maha.lord} Mahadasha")))
    }

    @Test
    fun beforeBirthNothingRunsSoTheAntarSectionIsLeftOut() {
        val blocks = build(at = Instant.parse("1990-01-01T00:00:00Z"))
        val tables = blocks.tables()
        assertEquals(2, tables.size)
        assertTrue(tables[1].highlight.isEmpty())
        assertFalse(blocks.contains(PdfBlock.Paragraph(en.runningNow, muted = true)))
    }

    @Test
    fun yogasAreTheDetectedOnesAndNameTheCancelledPlanet() {
        val lines = build().paragraphsUnder(en.yogasTitle)
        assertEquals(Yogas.detect(chart).size, lines.size)
        assertTrue(lines.toString(), lines.any { it.startsWith("• Budha-Aditya Yoga: Sun and Mercury") })
        assertTrue(lines.toString(), lines.any { it.startsWith("• Neecha Bhanga Raja Yoga (Sun): ") })
        assertTrue(lines.none { it.contains("Gaja Kesari") })
        assertTrue(build(Language.HINDI).paragraphsUnder("योग").any { it.contains("(सूर्य)") })
    }

    @Test
    fun mangalDoshaFollowsTheHouseMarsOccupies() {
        fun withMarsIn(house: Int) = chart.copy(planets = chart.planets.map { if (it.name == "Mars") it.copy(house = house) else it })

        listOf(1, 2, 4, 7, 8, 12).forEach { house ->
            assertEquals(listOf("Mangal Dosha is present: Mars is in house $house, one of the Mangal Dosha houses (1, 2, 4, 7, 8, 12)."),
                build(source = withMarsIn(house)).paragraphsUnder(en.mangalTitle))
        }
        listOf(3, 5, 6, 9, 10, 11).forEach { house ->
            assertEquals(listOf("Mangal Dosha is not present: Mars is in house $house, which is not a Mangal Dosha house."),
                build(source = withMarsIn(house)).paragraphsUnder(en.mangalTitle))
        }
    }

    @Test
    fun personalityPageIsTheFullFreeReading() {
        val reading = VedicInterpreter.interpret(chart, "personality", ageYears = 25, lang = "en")
        val page = build().dropWhile { it != PdfBlock.Heading(reading.title) }.drop(1)
            .takeWhile { it != PdfBlock.Heading(en.disclaimerTitle) }
        assertEquals(reading.sections.map { it.heading }, page.filterIsInstance<PdfBlock.SubHeading>().map { it.text })
        assertEquals(reading.sections.flatMap { it.paragraphs }, page.filterIsInstance<PdfBlock.Paragraph>().map { it.text })
    }

    @Test
    fun everyLanguageFillsEverySlot() {
        Language.entries.forEach { lang ->
            val texts = build(lang).flatMap { block ->
                when (block) {
                    is PdfBlock.Brand -> listOf(block.text)
                    is PdfBlock.Title -> listOf(block.text)
                    is PdfBlock.Subtitle -> listOf(block.text)
                    is PdfBlock.Heading -> listOf(block.text)
                    is PdfBlock.SubHeading -> listOf(block.text)
                    is PdfBlock.Paragraph -> listOf(block.text)
                    is PdfBlock.Fields -> block.rows.flatMap { listOf(it.first, it.second) }
                    is PdfBlock.Table -> block.header + block.rows.flatten()
                    is PdfBlock.Image, PdfBlock.PageBreak -> emptyList()
                }
            }
            texts.forEach { assertFalse("${lang.code}: $it", it.contains('{') || it.contains('}')) }
        }
    }

    @Test
    fun fileNameKeepsLettersOfAnyScriptAndDropsTheRest() {
        assertEquals("JeeveAstro-Kundli.pdf", KundliPdfContent.fileName(null))
        assertEquals("JeeveAstro-Kundli.pdf", KundliPdfContent.fileName("  /:* "))
        assertEquals("JeeveAstro-Kundli-Asha-Rao.pdf", KundliPdfContent.fileName(" Asha  Rao "))
        assertEquals("JeeveAstro-Kundli-a-b.pdf", KundliPdfContent.fileName("a/b"))
        assertEquals("JeeveAstro-Kundli-आशा.pdf", KundliPdfContent.fileName("आशा"))
    }

    @Test
    fun personNameIgnoresTheBlankFormDefault() {
        assertEquals("Asha", KundliPdfContent.personName(chart.input))
        assertNull(KundliPdfContent.personName(chart.input.copy(name = "Chart")))
        assertNull(KundliPdfContent.personName(chart.input.copy(name = " ")))
    }
}
