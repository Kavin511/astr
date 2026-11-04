package com.astroveda.app.ui.premium

import com.astroveda.app.billing.OfferCatalog
import com.astroveda.app.billing.OfferFixtures
import com.astroveda.app.billing.OfferFixtures.free
import com.astroveda.app.billing.OfferFixtures.recurring
import com.astroveda.app.billing.OfferSnapshot
import com.astroveda.app.billing.PhaseSnapshot
import com.astroveda.app.billing.RecurrenceModeCode
import com.astroveda.app.data.AstroSettings.Language
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.Period

/** Paywall wording built from pricing phases: the terms users agree to must match what Play charges. */
class PremiumCopyTest {

    private val en = PremiumText.en
    private val hi = PremiumText.forLanguage(Language.HINDI)
    private val enIn = PremiumCopy.locale(Language.ENGLISH)

    private val plans = OfferCatalog.planOptions(OfferFixtures.debugCatalog)
    private val yearlyTrial = plans.first()
    private val monthly = plans.last()
    private val yearlyPlain = OfferCatalog.planOptions(listOf(OfferFixtures.yearly)).single()

    private val intro = PhaseSnapshot(99_000_000L, "INR", "₹99", "P1M", 3, RecurrenceModeCode.FINITE_RECURRING)
    private val monthlyIntro = OfferCatalog.planOptions(
        listOf(
            OfferFixtures.monthly,
            OfferSnapshot("monthly", "intro", "t", emptyList(), listOf(intro, recurring(199_000_000L, "₹199", "P1M"))),
        ),
    ).single()

    @Test
    fun eachYearlyPlanShowsItsOwnSaving() {
        val twoYearly = OfferCatalog.planOptions(
            listOf(
                OfferFixtures.monthly,
                OfferFixtures.yearly,
                OfferSnapshot("yearly-plus", null, "t", emptyList(), listOf(recurring(1_499_000_000L, "₹1,499", "P1Y"))),
            ),
        )
        val badges = twoYearly.associate { it.basePlanId to PremiumCopy.saveBadge(it, twoYearly, en) }
        assertEquals("Save 58%", badges["yearly"])
        assertEquals("Save 37%", badges["yearly-plus"])
        assertNull(badges["monthly"])
        assertNull(PremiumCopy.saveBadge(yearlyPlain, listOf(yearlyPlain), en))
        assertEquals("58% बचत", PremiumCopy.saveBadge(yearlyTrial, plans, hi))
    }

    @Test
    fun durationsReadNaturally() {
        assertEquals("1 day", PremiumCopy.duration(Period.ofDays(1), en))
        assertEquals("7 days", PremiumCopy.duration(Period.ofDays(7), en))
        assertEquals("14 days", PremiumCopy.duration(Period.ofWeeks(2), en))
        assertEquals("1 month", PremiumCopy.duration(Period.ofMonths(1), en))
        assertEquals("3 months", PremiumCopy.duration(Period.ofMonths(3), en))
        assertEquals("1 year", PremiumCopy.duration(Period.ofYears(1), en))
        assertEquals("1 year", PremiumCopy.duration(Period.ofMonths(12), en))
        assertEquals("2 years", PremiumCopy.duration(Period.ofYears(2), en))
        assertEquals("7 दिन", PremiumCopy.duration(Period.ofDays(7), hi))
    }

    @Test
    fun trialTermsStateTheDateAndThePriceAfterTheTrial() {
        assertEquals(
            "7 days free, then ₹999/year. Cancel anytime in Google Play before 10 November 2026 and you won't be charged.",
            PremiumCopy.terms(yearlyTrial, "10 November 2026", en),
        )
        assertEquals(
            "7 दिन मुफ़्त, फिर ₹999/वर्ष। 10 नवंबर 2026 से पहले Google Play में कभी भी रद्द करें, आपसे कोई शुल्क नहीं लिया जाएगा।",
            PremiumCopy.terms(yearlyTrial, "10 नवंबर 2026", hi),
        )
    }

    @Test
    fun plainTermsFollowThePeriod() {
        assertEquals("Renews every year. Cancel anytime in Google Play.", PremiumCopy.terms(yearlyPlain, "", en))
        assertEquals("Auto-renews monthly. Cancel anytime in Google Play.", PremiumCopy.terms(monthly, "", en))
    }

    @Test
    fun introTermsNameIntroPriceLengthAndRegularPrice() {
        assertEquals(
            "₹99/month for 3 months, then ₹199/month. Cancel anytime in Google Play.",
            PremiumCopy.terms(monthlyIntro, "", en),
        )
    }

    @Test
    fun trialFollowedByIntroNamesBothSteps() {
        val trialThenIntro = OfferCatalog.planOptions(
            listOf(
                OfferFixtures.monthly,
                OfferSnapshot(
                    "monthly", "trial-intro", "t", emptyList(),
                    listOf(free("P7D"), intro, recurring(199_000_000L, "₹199", "P1M")),
                ),
            ),
        ).single()
        assertEquals(
            "7 days free, then ₹99/month for 3 months, then ₹199/month. " +
                "Cancel anytime in Google Play before 10 November 2026 and you won't be charged.",
            PremiumCopy.terms(trialThenIntro, "10 November 2026", en),
        )
        assertEquals(
            "Nothing is charged today. Your Google Play account will be charged ₹99 on 10 November 2026 " +
                "when the free trial ends, and the subscription then renews each month until you cancel in Google Play.",
            PremiumCopy.legal(trialThenIntro, "10 November 2026", en),
        )
    }

    @Test
    fun legalFooterFollowsTheSelectedPlan() {
        assertEquals(
            "Nothing is charged today. Your Google Play account will be charged ₹999 on 10 November 2026 " +
                "when the free trial ends, and the subscription then renews each year until you cancel in Google Play.",
            PremiumCopy.legal(yearlyTrial, "10 November 2026", en),
        )
        assertEquals(en.legalYearly, PremiumCopy.legal(yearlyPlain, "", en))
        assertEquals(en.legalMonthly, PremiumCopy.legal(monthly, "", en))
        assertEquals(en.legalMonthly, PremiumCopy.legal(null, "", en))
        assertTrue(en.legalYearly.contains("each year"))
        assertTrue(en.legalMonthly.contains("each month"))
    }

    @Test
    fun upgradeHintPrefersTheTrialThenTheDefaultPrice() {
        assertEquals("7 days free", PremiumCopy.upgradeHint(plans, en))
        assertEquals("7 दिन मुफ़्त", PremiumCopy.upgradeHint(plans, hi))
        val noTrial = OfferCatalog.planOptions(listOf(OfferFixtures.monthly, OfferFixtures.yearly))
        assertEquals("₹999/year", PremiumCopy.upgradeHint(noTrial, en))
        assertEquals("₹199/month", PremiumCopy.upgradeHint(listOf(monthly), en))
        assertNull(PremiumCopy.upgradeHint(emptyList(), en))
    }

    @Test
    fun yearlyShowsAWholeRupeePerMonthEquivalent() {
        assertEquals("₹83/month", PremiumCopy.perMonth(yearlyTrial, en, enIn))
        assertNull(PremiumCopy.perMonth(monthly, en, enIn))
    }

    @Test
    fun smallAmountsKeepTheirFraction() {
        val usd = PremiumCopy.money(832_500L, "USD", enIn)!!
        assertTrue(usd, usd.contains("0.83"))
        assertNull(PremiumCopy.money(1_000_000L, "NOT-A-CURRENCY", enIn))
    }

    @Test
    fun everyAppLanguageFormatsMoneyAndDatesWithLatinDigits() {
        val date = LocalDate.of(2026, 11, 10)
        for (lang in Language.entries) {
            val locale = PremiumCopy.locale(lang)
            val money = PremiumCopy.money(83_250_000L, "INR", locale)!!
            assertTrue("$lang money: $money", money.contains("83"))
            assertFalse("$lang money: $money", money.contains("83.25"))
            val formatted = PremiumCopy.formatDate(date, locale)
            assertTrue("$lang date: $formatted", formatted.contains("10") && formatted.contains("2026"))
        }
        assertEquals("10 November 2026", PremiumCopy.formatDate(date, enIn))
    }

    @Test
    fun fillReplacesEveryNamedSlot() {
        assertEquals("a-1-a", PremiumCopy.fill("{x}-{n}-{x}", "x" to "a", "n" to 1))
        assertEquals("{y}", PremiumCopy.fill("{y}", "x" to "a"))
    }
}
