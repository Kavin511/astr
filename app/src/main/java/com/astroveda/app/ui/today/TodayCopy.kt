package com.astroveda.app.ui.today

import com.astroveda.app.ui.l10n.AppFormat
import com.astroveda.core.AreaScore
import com.astroveda.core.AstroConstants
import com.astroveda.core.Band
import com.astroveda.core.DayFactor
import com.astroveda.core.DayFactorKind
import com.astroveda.core.DayScore
import com.astroveda.core.LifeArea
import com.astroveda.core.MuhurtaDay
import com.astroveda.core.Observance
import com.astroveda.core.ObservanceDay
import com.astroveda.core.Paksha
import com.astroveda.core.PanchangEngine
import com.astroveda.core.Phrases
import com.astroveda.core.SadeSatiPhase
import com.astroveda.core.Span
import com.astroveda.core.TimeWindow
import com.astroveda.core.suitsNewStarts
import com.astroveda.core.transitLine
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

internal fun String.fill(vararg pairs: Pair<String, String>): String =
    pairs.fold(this) { s, (k, v) -> s.replace("{$k}", v) }

internal fun TodayStrings.tithiName(index: Int): String = tithiNames[if (index == 29) 15 else index % 15]

internal fun TodayStrings.karanaName(index: Int): String = karanaNames[PanchangEngine.karanaType(index)]

internal fun TodayStrings.pakshaName(paksha: Paksha): String = when (paksha) {
    Paksha.SHUKLA -> shuklaPaksha
    Paksha.KRISHNA -> krishnaPaksha
}

internal fun TodayStrings.bandName(band: Band): String = when (band) {
    Band.FAVOURABLE -> bandFavourable
    Band.MIXED -> bandMixed
    Band.CAREFUL -> bandCareful
}

internal fun TodayStrings.observanceName(day: ObservanceDay): String =
    if (day.observance == Observance.SANKRANTI) sankrantiNames[day.signIndex!!]
    else observanceNames.getValue(day.observance)

internal fun Phrases.nakshatra(index: Int): String =
    AstroConstants.NAKSHATRAS[index].let { nakshatraName[it] ?: it }

internal fun Phrases.planet(name: String): String = planetName[name] ?: name

/**
 * "Amavasya upto 18:17, then Pratipada": each term with its end time while it
 * ends before [dayEnd], the later ones introduced by [TodayStrings.then].
 */
internal fun TodayStrings.spanLine(
    spans: List<Span>,
    dayEnd: Instant,
    name: (Int) -> String,
    time: (Instant) -> String,
): String = spans.mapIndexed { i, span ->
    val label = if (i == 0) name(span.index) else then.fill("name" to name(span.index))
    if (span.end.isBefore(dayEnd)) "$label ${upto.fill("time" to time(span.end))}" else label
}.joinToString(", ")

/** The one-line reason for the day score, from its strongest factor. */
internal fun TodayStrings.why(factor: DayFactor, phrases: Phrases, moonSignLord: String): String {
    val good = factor.points > 0
    fun house(h: Int) = arrayOf("ord" to phrases.ordHouse[h - 1], "area" to phrases.houseArea.getValue(h))
    fun planet() = "planet" to phrases.planet(factor.planet!!)
    return when (factor.kind) {
        DayFactorKind.CHANDRABALA ->
            if (factor.house == 8) whyChandrashtama else whyMoonHouse.fill(*house(factor.house!!))
        DayFactorKind.TARABALA ->
            (if (factor.points >= 0) whyTaraGood else whyTaraBad).fill("tara" to taraNames[factor.tara!! - 1])
        DayFactorKind.VARA_LORD -> when {
            factor.planet == moonSignLord -> whyVaraOwn.fill(planet())
            good -> whyVaraFriend.fill(planet(), "lord" to phrases.planet(moonSignLord))
            else -> whyVaraEnemy.fill(planet(), "lord" to phrases.planet(moonSignLord))
        }
        DayFactorKind.MAHADASHA -> (if (good) whyDashaGood else whyDashaBad).fill(planet())
        DayFactorKind.ANTARDASHA -> (if (good) whyAntarGood else whyAntarBad).fill(planet())
        DayFactorKind.JUPITER -> if (good) whyJupiterGood.fill(*house(factor.house!!)) else whyJupiterBad
        DayFactorKind.SADE_SATI -> when (factor.sadeSati) {
            SadeSatiPhase.RISING -> whySadeSatiRising
            SadeSatiPhase.PEAK -> whySadeSatiPeak
            else -> whySadeSatiSetting
        }
    }
}

/** [score] as the Today reading's overall score, with the reason line the Today card shows. */
internal fun TodayStrings.overall(score: DayScore, phrases: Phrases, moonSignLord: String): AreaScore =
    AreaScore(LifeArea.OVERALL, score.score, score.band, why(score.why, phrases, moonSignLord))

/** The practical tip: the band's advice plus what the Moon's house from the natal Moon brings. */
internal fun TodayStrings.tip(score: DayScore, phrases: Phrases): String {
    val advice = when (score.band) {
        Band.FAVOURABLE -> tipFavourable
        Band.MIXED -> tipMixed
        Band.CAREFUL -> tipCareful
    }
    return listOfNotNull(advice, phrases.transitLine(score.moonHouse, score.newStarts)).joinToString(" ")
}

/** The purposes card's title: it names a good day to start only when [day] suits one. */
internal fun TodayStrings.goodForHeading(day: MuhurtaDay): String = if (day.suitsNewStarts) goodForTitle else today

/** Nanda, Bhadra, Jaya, Rikta and Purna tithis at 0..4; Amavasya at 5. */
private fun tithiGroup(tithi: Int): Int = if (tithi == 29) 5 else tithi % 15 % 5

internal fun TodayStrings.dayDo(tithi: Int): String = doLine.fill("tip" to dayDos[tithiGroup(tithi)])

internal fun TodayStrings.dayDont(tithi: Int): String = dontLine.fill("tip" to dayDonts[tithiGroup(tithi)])

internal fun TodayStrings.remedy(varaLord: String, phrases: Phrases): String =
    remedyLine.fill("remedy" to phrases.remedy.getValue(varaLord))

/** Clock times in the app language, rounded to the minute; times off [day] carry their date. */
internal class TimeFormat(locale: Locale, private val zone: ZoneId, is24Hour: Boolean, private val day: LocalDate) {
    private val clock = AppFormat.clock(locale, is24Hour)
    private val dayMonth = DateTimeFormatter.ofPattern("d MMM", locale)

    fun time(t: Instant): String {
        val local = t.plusSeconds(30).atZone(zone)
        val clockText = clock.format(local)
        return if (local.toLocalDate() == day) clockText else "$clockText, ${dayMonth.format(local)}"
    }

    fun range(w: TimeWindow): String = "${time(w.start)} – ${time(w.end)}"
}
