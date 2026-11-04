package com.astroveda.app.ui.premium

import com.astroveda.app.billing.OfferCatalog
import com.astroveda.app.billing.PhaseSnapshot
import com.astroveda.app.billing.PlanOption
import com.astroveda.app.billing.PlanPeriod
import com.astroveda.app.billing.RecurrenceModeCode
import com.astroveda.app.data.AstroSettings
import java.text.NumberFormat
import java.time.LocalDate
import java.time.Period
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Currency
import java.util.Locale

/** Paywall copy derived from a plan's pricing phases, in a given [PremiumStrings] table. */
object PremiumCopy {

    /** The app language's Indian locale, with Latin digits. */
    fun locale(lang: AstroSettings.Language): Locale =
        Locale.Builder()
            .setLanguage(lang.code)
            .setRegion("IN")
            .setUnicodeLocaleKeyword("nu", "latn")
            .build()

    fun fill(template: String, vararg values: Pair<String, Any>): String =
        values.fold(template) { text, (key, value) -> text.replace("{$key}", value.toString()) }

    fun duration(p: Period, t: PremiumStrings): String {
        val months = p.toTotalMonths()
        return when {
            months == 0L -> if (p.days == 1) t.oneDay else fill(t.days, "n" to p.days)
            months % 12 == 0L -> (months / 12).let { if (it == 1L) t.oneYear else fill(t.years, "n" to it) }
            else -> if (months == 1L) t.oneMonth else fill(t.months, "n" to months)
        }
    }

    fun pricePer(price: String, period: PlanPeriod, t: PremiumStrings): String =
        fill(if (period == PlanPeriod.YEARLY) t.pricePerYear else t.pricePerMonth, "price" to price)

    fun recurringPrice(p: PlanOption, t: PremiumStrings): String = pricePer(p.recurring.formattedPrice, p.period, t)

    fun trialBadge(trial: Period, t: PremiumStrings): String = fill(t.trialBadge, "duration" to duration(trial, t))

    fun periodLabel(period: PlanPeriod, t: PremiumStrings): String =
        if (period == PlanPeriod.YEARLY) t.yearly else t.monthly

    fun planTitle(period: PlanPeriod?, t: PremiumStrings): String =
        if (period == PlanPeriod.YEARLY) t.yearlyPlan else t.monthlyPlan

    /** "₹83/month" for a yearly plan; null for monthly plans or an unknown currency. */
    fun perMonth(p: PlanOption, t: PremiumStrings, locale: Locale): String? {
        if (p.period != PlanPeriod.YEARLY) return null
        val amount = money(OfferCatalog.monthlyEquivalentMicros(p), p.recurring.currencyCode, locale) ?: return null
        return pricePer(amount, PlanPeriod.MONTHLY, t)
    }

    /** [micros] in [currencyCode]; whole units from 10 upwards, so ₹83.25 reads "₹83". */
    fun money(micros: Long, currencyCode: String, locale: Locale): String? = runCatching {
        val format = NumberFormat.getCurrencyInstance(locale)
        format.currency = Currency.getInstance(currencyCode)
        if (micros >= 10_000_000L) format.maximumFractionDigits = 0
        format.format(micros / 1_000_000.0)
    }.getOrNull()

    fun formatDate(date: LocalDate, locale: Locale): String =
        date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.LONG).withLocale(locale))

    /** The terms line under the plans: trial, intro price or plain renewal, for [p]. */
    fun terms(p: PlanOption, trialEndDate: String, t: PremiumStrings): String {
        val price = recurringPrice(p, t)
        val trial = p.trial
        val intro = p.intro
        val introLength = intro?.let(OfferCatalog::lengthOf)
        return when {
            trial != null -> {
                val then = if (intro != null && introLength != null) {
                    fill(t.introThen, "intro" to introPrice(intro, t), "duration" to duration(introLength, t), "price" to price)
                } else {
                    price
                }
                fill(t.termsTrial, "trial" to duration(trial, t), "price" to then, "date" to trialEndDate)
            }
            intro != null && introLength != null ->
                fill(t.termsIntro, "intro" to introPrice(intro, t), "duration" to duration(introLength, t), "price" to price)
            p.period == PlanPeriod.YEARLY -> t.termsYearly
            else -> t.termsMonthly
        }
    }

    /** The legal footer for [p]; null means no plan data, which keeps the 1.0 monthly wording. */
    fun legal(p: PlanOption?, trialEndDate: String, t: PremiumStrings): String = when {
        p?.trial != null -> fill(
            if (p.period == PlanPeriod.YEARLY) t.legalTrialYearly else t.legalTrialMonthly,
            "price" to OfferCatalog.firstCharge(p).formattedPrice,
            "date" to trialEndDate,
        )
        p?.period == PlanPeriod.YEARLY -> t.legalYearly
        else -> t.legalMonthly
    }

    /** "Save 58%" for a yearly [p] against the monthly plan among [plans]; null when there is no such saving. */
    fun saveBadge(p: PlanOption, plans: List<PlanOption>, t: PremiumStrings): String? =
        plans.firstOrNull { it.period == PlanPeriod.MONTHLY }
            ?.let { OfferCatalog.savingsPercent(it, p) }
            ?.let { fill(t.saveBadge, "percent" to it) }

    /** Short upgrade CTA: "7 days free" when a trial is offered, else the default plan's price. */
    fun upgradeHint(options: List<PlanOption>, t: PremiumStrings): String? {
        options.firstNotNullOfOrNull { it.trial }?.let { return trialBadge(it, t) }
        return OfferCatalog.defaultChoice(options)?.let { recurringPrice(it, t) }
    }

    private fun introPrice(intro: PhaseSnapshot, t: PremiumStrings): String {
        if (intro.recurrenceMode != RecurrenceModeCode.FINITE_RECURRING) return intro.formattedPrice
        return OfferCatalog.periodOf(intro.billingPeriod)?.let { pricePer(intro.formattedPrice, it, t) }
            ?: intro.formattedPrice
    }
}
