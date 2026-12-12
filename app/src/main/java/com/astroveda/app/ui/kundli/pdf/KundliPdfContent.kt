package com.astroveda.app.ui.kundli.pdf

import com.astroveda.app.data.AstroSettings.Language
import com.astroveda.app.ui.kundli.KundliFormat
import com.astroveda.app.ui.kundli.KundliNames
import com.astroveda.app.ui.kundli.KundliStrings
import com.astroveda.app.ui.kundli.KundliText
import com.astroveda.app.ui.kundli.fill
import com.astroveda.core.Ayanamsa
import com.astroveda.core.BirthInput
import com.astroveda.core.Chart
import com.astroveda.core.CurrentDasha
import com.astroveda.core.Dasha
import com.astroveda.core.DashaPeriod
import com.astroveda.core.Placement
import com.astroveda.core.VedicInterpreter
import com.astroveda.core.VimshottariDasha
import com.astroveda.core.Yogas
import com.astroveda.core.phrasesFor
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.Period
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

/** Everything the Kundli PDF says, in one language, built from the chart alone. */
object KundliPdfContent {

    const val BRAND = "JeeveAstro"

    private val MANGAL_DOSHA_HOUSES = setOf(1, 2, 4, 7, 8, 12)
    private val DASHA_WEIGHTS = listOf(1.3f, 1.5f, 1.5f, 0.8f)
    private const val NEECHA_BHANGA = "neechaBhanga"

    fun build(
        chart: Chart,
        cityLabel: String?,
        ayanamsa: Ayanamsa,
        lang: Language,
        now: Instant,
        today: LocalDate,
    ): List<PdfBlock> {
        val k = KundliText.forLanguage(lang)
        val p = KundliPdfText.forLanguage(lang)
        val names = KundliNames(lang.code)
        val locale = KundliFormat.locale(lang.code)
        val dasha = VimshottariDasha.compute(chart, now)
        val zone = ZoneId.of(chart.input.tz)
        val personality = VedicInterpreter.interpret(
            chart, "personality", ageYears = ageOn(chart.input, today), lang = lang.code,
        )
        return buildList {
            add(PdfBlock.Brand(BRAND))
            add(PdfBlock.Title(p.docTitle))
            personName(chart.input)?.let { add(PdfBlock.Subtitle(it)) }
            add(PdfBlock.Fields(coverFields(chart, cityLabel, ayanamsa, k, p, locale)))
            add(PdfBlock.Paragraph(p.generatedOn.fill("date" to longDate(today, locale)), muted = true))
            add(PdfBlock.Paragraph(p.coverNote, muted = true))

            add(PdfBlock.PageBreak)
            add(PdfBlock.Heading(p.rasiTitle))
            add(PdfBlock.Image(PdfChart.RASI))
            add(PdfBlock.Heading(p.navamsaTitle))
            add(PdfBlock.Image(PdfChart.NAVAMSA))

            add(PdfBlock.PageBreak)
            add(PdfBlock.Heading(p.planetsTitle))
            add(planetTable(chart, names, k, p, locale))
            add(PdfBlock.Heading(k.vimshottari))
            add(PdfBlock.SubHeading(p.mahaTitle))
            add(mahaTable(dasha, zone, names, k, p, locale))
            dasha.current?.let { current ->
                add(PdfBlock.SubHeading(p.antarTitle.fill("planet" to names.planet(current.maha.lord))))
                add(antarTable(current, now, zone, names, k, p, locale))
                add(PdfBlock.Paragraph(p.runningNow, muted = true))
            }

            add(PdfBlock.PageBreak)
            add(PdfBlock.Heading(p.yogasTitle))
            yogaLines(chart, names, lang.code).ifEmpty { listOf(p.noYogas) }.forEach { add(PdfBlock.Paragraph(it)) }
            add(PdfBlock.Heading(p.mangalTitle))
            add(PdfBlock.Paragraph(mangalLine(chart, p, locale)))

            add(PdfBlock.PageBreak)
            add(PdfBlock.Heading(personality.title))
            personality.sections.forEach { section ->
                if (section.heading.isNotBlank()) add(PdfBlock.SubHeading(section.heading))
                section.paragraphs.forEach { add(PdfBlock.Paragraph(it)) }
            }

            add(PdfBlock.Heading(p.disclaimerTitle))
            add(PdfBlock.Paragraph(p.disclaimer, muted = true))
        }
    }

    /** "Pushya-Kundli-<name>.pdf", keeping letters and digits of any script. */
    fun fileName(personName: String?): String {
        val slug = personName.orEmpty().replace(Regex("[^\\p{L}\\p{M}\\p{N}]+"), "-").trim('-').take(40).trimEnd('-')
        return if (slug.isEmpty()) "$BRAND-Kundli.pdf" else "$BRAND-Kundli-$slug.pdf"
    }

    /** The name typed at birth entry, or null when none was given. */
    fun personName(birth: BirthInput): String? = birth.name.takeUnless { it.isBlank() || it == "Chart" }

    private fun coverFields(
        chart: Chart,
        cityLabel: String?,
        ayanamsa: Ayanamsa,
        k: KundliStrings,
        p: KundliPdfStrings,
        locale: Locale,
    ): List<Pair<String, String>> {
        val b = chart.input
        val birth = LocalDateTime.of(b.year, b.month, b.day, b.hour, b.minute, b.second)
        val offset = ZoneId.of(b.tz).rules.getOffset(birth)
        return listOfNotNull(
            p.fieldDate to longDate(birth.toLocalDate(), locale),
            p.fieldTime to birth.toLocalTime().format(KundliFormat.localized(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT), locale)),
            cityLabel?.takeIf { it.isNotBlank() }?.let { p.fieldPlace to it },
            p.fieldCoordinates to "${KundliFormat.decimal(b.lat, 4, locale)}°, ${KundliFormat.decimal(b.lon, 4, locale)}°",
            p.fieldTimeZone to "${b.tz} (UTC${if (offset == ZoneOffset.UTC) "" else offset.id})",
            p.fieldAyanamsa to
                "${k.ayanamsaNames[ayanamsa.name] ?: ayanamsa.label} (${KundliFormat.decimal(chart.ayanamsa, 4, locale)}°)",
            p.fieldHouses to p.wholeSign,
        )
    }

    private fun planetTable(
        chart: Chart,
        names: KundliNames,
        k: KundliStrings,
        p: KundliPdfStrings,
        locale: Locale,
    ): PdfBlock.Table {
        fun row(label: String, placement: Placement) = listOf(
            label,
            names.sign(placement.signIndex),
            KundliFormat.degreesMinutes(placement.degreesInSign, locale),
            names.nakshatra(placement.nakshatra),
            KundliFormat.integer(placement.pada, locale),
            KundliFormat.integer(placement.house, locale),
            if (placement.retrograde) p.retroYes else "",
        )
        return PdfBlock.Table(
            header = listOf(k.colGraha, k.colSign, p.colDegree, k.colNakshatra, k.colPada, k.colHouse, p.colRetro),
            weights = listOf(1.2f, 1.2f, 0.9f, 1.6f, 0.6f, 0.6f, 0.9f),
            rows = listOf(row(p.lagnaRow, chart.ascendant)) + chart.planets.map { row(names.planet(it.name), it) },
        )
    }

    private fun mahaTable(
        dasha: Dasha,
        zone: ZoneId,
        names: KundliNames,
        k: KundliStrings,
        p: KundliPdfStrings,
        locale: Locale,
    ): PdfBlock.Table = PdfBlock.Table(
        header = listOf(k.colLord, p.colFrom, p.colTo, p.colYears),
        weights = DASHA_WEIGHTS,
        rows = dasha.mahaDashas.map { periodRow(it, 1, zone, names, locale) },
        highlight = dasha.mahaDashas.indices.filter { dasha.mahaDashas[it] == dasha.current?.maha }.toSet(),
    )

    private fun antarTable(
        current: CurrentDasha,
        now: Instant,
        zone: ZoneId,
        names: KundliNames,
        k: KundliStrings,
        p: KundliPdfStrings,
        locale: Locale,
    ): PdfBlock.Table = PdfBlock.Table(
        header = listOf(k.colLord, p.colFrom, p.colTo, p.colYears),
        weights = DASHA_WEIGHTS,
        rows = current.antarDashas.map { periodRow(it, 2, zone, names, locale) },
        highlight = current.antarDashas.indices.filter { current.antarDashas[it].contains(now) }.toSet(),
    )

    private fun yogaLines(chart: Chart, names: KundliNames, langCode: String): List<String> {
        val phrases = phrasesFor(langCode)
        return Yogas.detect(chart).map { yoga ->
            val name = phrases.yogaName[yoga.key] ?: yoga.key
            phrases.yogaLine.fill(
                "name" to if (yoga.key == NEECHA_BHANGA) "$name (${yoga.planets.joinToString(", ") { names.planet(it) }})" else name,
                "desc" to (phrases.yogaDesc[yoga.key] ?: ""),
            )
        }
    }

    private fun mangalLine(chart: Chart, p: KundliPdfStrings, locale: Locale): String {
        val mars = chart.planet("Mars")
        val template = if (mars.house in MANGAL_DOSHA_HOUSES) p.mangalPresent else p.mangalAbsent
        return template.fill(
            "house" to KundliFormat.integer(mars.house, locale),
            "houses" to MANGAL_DOSHA_HOUSES.joinToString(", ") { KundliFormat.integer(it, locale) },
        )
    }

    private fun periodRow(period: DashaPeriod, yearDigits: Int, zone: ZoneId, names: KundliNames, locale: Locale) = listOf(
        names.planet(period.lord),
        KundliFormat.date(period.startDate, zone, locale),
        KundliFormat.date(period.endDate, zone, locale),
        KundliFormat.decimal(period.years, yearDigits, locale),
    )

    private fun DashaPeriod.contains(instant: Instant): Boolean =
        !instant.isBefore(OffsetDateTime.parse(startDate).toInstant()) &&
            instant.isBefore(OffsetDateTime.parse(endDate).toInstant())

    private fun longDate(date: LocalDate, locale: Locale): String =
        date.format(KundliFormat.localized(DateTimeFormatter.ofLocalizedDate(FormatStyle.LONG), locale))

    private fun ageOn(birth: BirthInput, today: LocalDate): Int? =
        runCatching { Period.between(LocalDate.of(birth.year, birth.month, birth.day), today).years }
            .getOrNull()?.takeIf { it in 0..120 }
}
