package com.astroveda.app.billing

import com.astroveda.app.billing.OfferFixtures.free
import com.astroveda.app.billing.OfferFixtures.monthly
import com.astroveda.app.billing.OfferFixtures.recurring
import com.astroveda.app.billing.OfferFixtures.yearly
import com.astroveda.app.billing.OfferFixtures.yearlyTrial
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.Period
import java.time.ZoneId
import java.time.ZonedDateTime

/** Play offer list → paywall plans, across the configurations Play Console allows. */
class OfferCatalogTest {

    private val ist = ZoneId.of("Asia/Kolkata")

    // --- periodOf -------------------------------------------------------------

    @Test
    fun periodOfAcceptsOnlyMonthAndYear() {
        assertEquals(PlanPeriod.MONTHLY, OfferCatalog.periodOf("P1M"))
        assertEquals(PlanPeriod.YEARLY, OfferCatalog.periodOf("P1Y"))
        assertEquals(PlanPeriod.YEARLY, OfferCatalog.periodOf("P12M"))
        assertNull(OfferCatalog.periodOf("P3M"))
        assertNull(OfferCatalog.periodOf("P6M"))
        assertNull(OfferCatalog.periodOf("P1W"))
        assertNull(OfferCatalog.periodOf("P30D"))
        assertNull(OfferCatalog.periodOf("P1M1D"))
        assertNull(OfferCatalog.periodOf(""))
        assertNull(OfferCatalog.periodOf("monthly"))
    }

    // --- planOptions: configurations -----------------------------------------

    @Test
    fun emptyListHasNoPlans() {
        assertTrue(OfferCatalog.planOptions(emptyList()).isEmpty())
        assertNull(OfferCatalog.defaultChoice(emptyList()))
    }

    @Test
    fun monthlyOnlyIsOnePlainMonthlyPlan() {
        val plans = OfferCatalog.planOptions(listOf(monthly))
        assertEquals(1, plans.size)
        val p = plans.single()
        assertEquals("monthly", p.basePlanId)
        assertNull(p.offerId)
        assertEquals("fixture-monthly", p.offerToken)
        assertEquals(PlanPeriod.MONTHLY, p.period)
        assertEquals(199_000_000L, p.recurring.priceMicros)
        assertNull(p.trial)
        assertNull(p.intro)
        assertSame(p, OfferCatalog.defaultChoice(plans))
    }

    @Test
    fun monthlyAndYearlySortYearlyFirstAndDefaultToYearly() {
        val plans = OfferCatalog.planOptions(listOf(monthly, yearly))
        assertEquals(listOf("yearly", "monthly"), plans.map { it.basePlanId })
        assertEquals(PlanPeriod.YEARLY, OfferCatalog.defaultChoice(plans)?.period)
    }

    @Test
    fun yearlyOnlyIsOneYearlyPlan() {
        val plans = OfferCatalog.planOptions(listOf(yearly))
        assertEquals(listOf(PlanPeriod.YEARLY), plans.map { it.period })
        assertEquals("yearly", OfferCatalog.defaultChoice(plans)?.basePlanId)
    }

    @Test
    fun eligibleTrialOfferIsPreferredOverItsBasePlan() {
        val plans = OfferCatalog.planOptions(listOf(monthly, yearly, yearlyTrial))
        val y = plans.first()
        assertEquals("yearly", y.basePlanId)
        assertEquals("trial-7d", y.offerId)
        assertEquals("fixture-yearly-trial", y.offerToken)
        assertEquals(Period.ofDays(7), y.trial)
        assertEquals(999_000_000L, y.recurring.priceMicros)
        assertNull(plans[1].trial)
    }

    @Test
    fun ineligibleTrialIsAbsentSoTheBasePlanIsOffered() {
        val y = OfferCatalog.planOptions(listOf(monthly, yearly)).first()
        assertNull(y.offerId)
        assertNull(y.trial)
        assertEquals("fixture-yearly", y.offerToken)
    }

    @Test
    fun offerOrderInPlayResponseDoesNotMatter() {
        assertEquals(
            OfferCatalog.planOptions(listOf(monthly, yearly, yearlyTrial)),
            OfferCatalog.planOptions(listOf(yearlyTrial, monthly, yearly)),
        )
    }

    @Test
    fun debugCatalogShowsYearlyTrialThenMonthly() {
        val plans = OfferCatalog.planOptions(OfferFixtures.debugCatalog)
        assertEquals(listOf("trial-7d", null), plans.map { it.offerId })
        assertEquals(listOf(PlanPeriod.YEARLY, PlanPeriod.MONTHLY), plans.map { it.period })
    }

    @Test
    fun introPricePhaseIsCarriedOnTheOption() {
        val intro = PhaseSnapshot(99_000_000L, "INR", "₹99", "P1M", 3, RecurrenceModeCode.FINITE_RECURRING)
        val introOffer = offer("monthly", "intro-99", listOf(intro, recurring(199_000_000L, "₹199", "P1M")))
        val p = OfferCatalog.planOptions(listOf(monthly, introOffer)).single()
        assertEquals("intro-99", p.offerId)
        assertEquals(intro, p.intro)
        assertNull(p.trial)
        assertEquals(Period.ofMonths(3), OfferCatalog.lengthOf(intro))
        assertEquals(intro, OfferCatalog.firstCharge(p))
    }

    @Test
    fun trialBeatsIntroAndTheLongestTrialWins() {
        val intro = offer(
            "yearly", "intro",
            listOf(
                PhaseSnapshot(499_000_000L, "INR", "₹499", "P1Y", 1, RecurrenceModeCode.FINITE_RECURRING),
                recurring(999_000_000L, "₹999", "P1Y"),
            ),
        )
        val week = offer("yearly", "trial-1w", listOf(free("P1W"), recurring(999_000_000L, "₹999", "P1Y")))
        val month = offer("yearly", "trial-1m", listOf(free("P1M"), recurring(999_000_000L, "₹999", "P1Y")))
        val p = OfferCatalog.planOptions(listOf(yearly, intro, week, month)).single()
        assertEquals("trial-1m", p.offerId)
        assertEquals(Period.ofMonths(1), p.trial)
    }

    @Test
    fun trialLengthsCoverDaysWeeksMonthsAndCycleCounts() {
        fun trial(period: String, cycles: Int = 1) =
            OfferCatalog.trialOf(offer("yearly", "t", listOf(free(period, cycles), recurring(1L, "x", "P1Y"))))
        assertEquals(Period.ofDays(7), trial("P7D"))
        assertEquals(Period.ofDays(7), trial("P1W"))
        assertEquals(Period.ofDays(14), trial("P1W", cycles = 2))
        assertEquals(Period.ofMonths(1), trial("P1M"))
        assertEquals(Period.ofDays(3), trial("P3D", cycles = 0))
        assertNull(OfferCatalog.trialOf(yearly))
    }

    @Test
    fun nonMonthlyYearlyAndPrepaidBasePlansAreIgnored() {
        val quarterly = offer("quarterly", null, listOf(recurring(499_000_000L, "₹499", "P3M")))
        val weekly = offer("weekly", null, listOf(recurring(59_000_000L, "₹59", "P1W")))
        val prepaid = offer(
            "prepaid",
            null,
            listOf(PhaseSnapshot(999_000_000L, "INR", "₹999", "P1Y", 1, RecurrenceModeCode.NON_RECURRING)),
        )
        val installment = yearly.copy(basePlanId = "installments", isInstallment = true)
        val plans = OfferCatalog.planOptions(listOf(quarterly, weekly, prepaid, installment, monthly))
        assertEquals(listOf("monthly"), plans.map { it.basePlanId })
    }

    @Test
    fun hiddenAndWinbackOffersAreIgnored() {
        val hiddenTrial = yearlyTrial.copy(offerId = "staff", tags = listOf("hidden"))
        val winback = yearlyTrial.copy(offerId = "winback-30", tags = listOf("winback"))
        val p = OfferCatalog.planOptions(listOf(yearly, hiddenTrial, winback)).single()
        assertNull(p.offerId)
        assertNull(p.trial)
    }

    @Test
    fun hiddenBasePlanDropsTheWholePlan() {
        val hiddenYearly = yearly.copy(tags = listOf("hidden"))
        val hiddenTrial = yearlyTrial.copy(tags = listOf("trial", "hidden"))
        val plans = OfferCatalog.planOptions(listOf(monthly, hiddenYearly, hiddenTrial))
        assertEquals(listOf("monthly"), plans.map { it.basePlanId })
    }

    @Test
    fun offersWithoutTheirBasePlanAreIgnored() {
        assertTrue(OfferCatalog.planOptions(listOf(yearlyTrial)).isEmpty())
    }

    @Test
    fun introThatCannotBeDescribedFallsBackToTheBasePlan() {
        val weeklyIntro = offer(
            "monthly", "weekly-intro",
            listOf(
                PhaseSnapshot(19_000_000L, "INR", "₹19", "P1W", 4, RecurrenceModeCode.FINITE_RECURRING),
                recurring(199_000_000L, "₹199", "P1M"),
            ),
        )
        val p = OfferCatalog.planOptions(listOf(monthly, weeklyIntro)).single()
        assertNull(p.offerId)
        assertNull(p.intro)
    }

    // --- prices -----------------------------------------------------------------

    @Test
    fun monthlyEquivalentDividesYearlyByTwelve() {
        val (y, m) = OfferCatalog.planOptions(listOf(monthly, yearly))
        assertEquals(83_250_000L, OfferCatalog.monthlyEquivalentMicros(y))
        assertEquals(199_000_000L, OfferCatalog.monthlyEquivalentMicros(m))
    }

    @Test
    fun savingsRoundDownAndHideBelowTenPercent() {
        val (y, m) = OfferCatalog.planOptions(listOf(monthly, yearly))
        assertEquals(58, OfferCatalog.savingsPercent(m, y))
        assertEquals(57, OfferCatalog.savingsPercent(plan(100, "P1M"), plan(515, "P1Y")))
        assertEquals(10, OfferCatalog.savingsPercent(plan(100, "P1M"), plan(1080, "P1Y")))
        assertNull(OfferCatalog.savingsPercent(plan(100, "P1M"), plan(1081, "P1Y")))
        assertNull(OfferCatalog.savingsPercent(plan(100, "P1M"), plan(1300, "P1Y")))
        assertNull(OfferCatalog.savingsPercent(y, m))
    }

    @Test
    fun savingsNeedTheSameCurrency() {
        val usdYearly = plan(999, "P1Y", currency = "USD")
        assertNull(OfferCatalog.savingsPercent(plan(199, "P1M"), usdYearly))
    }

    // --- relaunch ---------------------------------------------------------------

    @Test
    fun relaunchFindsTheSameOfferWithItsFreshToken() {
        val chosen = OfferCatalog.planOptions(listOf(monthly, yearly, yearlyTrial)).first()
        val fresh = listOf(monthly, yearly, yearlyTrial.copy(offerToken = "fresh-token"))
        assertEquals("fresh-token", OfferCatalog.relaunchOffer(fresh, chosen)?.offerToken)
    }

    @Test
    fun relaunchRefusesWhenTheTrialVanished() {
        val chosen = OfferCatalog.planOptions(listOf(monthly, yearly, yearlyTrial)).first()
        assertNull(OfferCatalog.relaunchOffer(listOf(monthly, yearly), chosen))
    }

    @Test
    fun relaunchRefusesWhenTermsChanged() {
        val chosen = OfferCatalog.planOptions(listOf(yearly, yearlyTrial)).first()
        val shorterTrial = yearlyTrial.copy(phases = listOf(free("P3D"), recurring(999_000_000L, "₹999", "P1Y")))
        val dearer = yearlyTrial.copy(phases = listOf(free("P7D"), recurring(1_199_000_000L, "₹1,199", "P1Y")))
        assertNull(OfferCatalog.relaunchOffer(listOf(yearly, shorterTrial), chosen))
        assertNull(OfferCatalog.relaunchOffer(listOf(yearly, dearer), chosen))
    }

    @Test
    fun relaunchIgnoresPriceFormattingDrift() {
        val chosen = OfferCatalog.planOptions(listOf(yearly, yearlyTrial)).first()
        val reformatted = yearlyTrial.copy(
            offerToken = "fresh-token",
            phases = listOf(free("P7D"), recurring(999_000_000L, "₹999.00", "P1Y")),
        )
        assertEquals("fresh-token", OfferCatalog.relaunchOffer(listOf(yearly, reformatted), chosen)?.offerToken)
    }

    @Test
    fun relaunchOfBasePlanIgnoresANewlyEligibleTrial() {
        val chosen = OfferCatalog.planOptions(listOf(yearly)).single()
        assertEquals("fixture-yearly", OfferCatalog.relaunchOffer(listOf(yearly, yearlyTrial), chosen)?.offerToken)
    }

    // --- trial end ----------------------------------------------------------------

    @Test
    fun trialEndAddsTheTrialInLocalTime() {
        val bought = ZonedDateTime.of(2026, 11, 3, 10, 0, 0, 0, ist).toInstant()
        assertEquals(
            ZonedDateTime.of(2026, 11, 10, 10, 0, 0, 0, ist).toInstant(),
            OfferCatalog.trialEnd(bought, Period.ofDays(7), ist),
        )
        val endOfJanuary = ZonedDateTime.of(2027, 1, 31, 9, 0, 0, 0, ist).toInstant()
        assertEquals(
            ZonedDateTime.of(2027, 2, 28, 9, 0, 0, 0, ist).toInstant(),
            OfferCatalog.trialEnd(endOfJanuary, Period.ofMonths(1), ist),
        )
        assertEquals(Instant.EPOCH.plusSeconds(7 * 86_400L), OfferCatalog.trialEnd(Instant.EPOCH, Period.ofDays(7), ZoneId.of("UTC")))
    }

    // --- persistence --------------------------------------------------------------

    @Test
    fun offersSurviveTheJsonCacheRoundTrip() {
        val serializer = ListSerializer(OfferSnapshot.serializer())
        val json = Json { ignoreUnknownKeys = true }
        val restored = json.decodeFromString(serializer, json.encodeToString(serializer, OfferFixtures.debugCatalog))
        assertEquals(OfferFixtures.debugCatalog, restored)
        assertEquals(OfferCatalog.planOptions(OfferFixtures.debugCatalog), OfferCatalog.planOptions(restored))
    }

    private fun offer(basePlanId: String, offerId: String?, phases: List<PhaseSnapshot>) =
        OfferSnapshot(basePlanId, offerId, "token-$basePlanId-$offerId", emptyList(), phases)

    private fun plan(rupees: Long, period: String, currency: String = "INR"): PlanOption =
        OfferCatalog.planOptions(
            listOf(offer("p$period", null, listOf(recurring(rupees * 1_000_000L, "₹$rupees", period, currency)))),
        ).single()
}
