package com.astroveda.app.billing

import kotlinx.serialization.Serializable
import java.time.Instant
import java.time.Period
import java.time.ZoneId

/** Play-SDK-free view of one `ProductDetails.PricingPhase`. */
@Serializable
data class PhaseSnapshot(
    val priceMicros: Long,
    val currencyCode: String,
    val formattedPrice: String,
    val billingPeriod: String,
    val cycleCount: Int,
    val recurrenceMode: Int,
)

/** Play-SDK-free view of one `ProductDetails.SubscriptionOfferDetails` (a base plan when [offerId] is null). */
@Serializable
data class OfferSnapshot(
    val basePlanId: String,
    val offerId: String?,
    val offerToken: String,
    val tags: List<String>,
    val phases: List<PhaseSnapshot>,
    val isInstallment: Boolean = false,
)

enum class PlanPeriod { MONTHLY, YEARLY }

/** One plan the paywall offers: the best eligible offer of an auto-renewing base plan. */
data class PlanOption(
    val basePlanId: String,
    val offerId: String?,
    val offerToken: String,
    val period: PlanPeriod,
    val recurring: PhaseSnapshot,
    val trial: Period?,
    val intro: PhaseSnapshot?,
)

/** Mirrors `ProductDetails.RecurrenceMode`. */
object RecurrenceModeCode {
    const val INFINITE_RECURRING = 1
    const val FINITE_RECURRING = 2
    const val NON_RECURRING = 3
}

/** Turns the eligible offers Play returns for the Premium product into the plans the paywall shows. */
object OfferCatalog {

    private val IGNORED_TAGS = setOf("hidden", "winback")

    /** P1M → MONTHLY, P1Y / P12M → YEARLY, anything else (P3M, P1W, malformed) → null. */
    fun periodOf(isoPeriod: String): PlanPeriod? {
        val period = parse(isoPeriod) ?: return null
        if (period.days != 0) return null
        return when (period.toTotalMonths()) {
            1L -> PlanPeriod.MONTHLY
            12L -> PlanPeriod.YEARLY
            else -> null
        }
    }

    /** The phase that repeats until the user cancels, or null for prepaid / fixed-term plans. */
    fun recurringPhase(o: OfferSnapshot): PhaseSnapshot? =
        o.phases.lastOrNull { it.recurrenceMode == RecurrenceModeCode.INFINITE_RECURRING }

    /** Length of the free-trial phase, or null when the offer has none. */
    fun trialOf(o: OfferSnapshot): Period? =
        o.phases
            .firstOrNull { it.priceMicros == 0L && it.recurrenceMode != RecurrenceModeCode.INFINITE_RECURRING }
            ?.let(::lengthOf)

    /** The first discounted paid phase before the recurring price, or null. */
    fun introOf(o: OfferSnapshot): PhaseSnapshot? =
        o.phases.firstOrNull {
            it.priceMicros > 0L &&
                (it.recurrenceMode == RecurrenceModeCode.FINITE_RECURRING ||
                    it.recurrenceMode == RecurrenceModeCode.NON_RECURRING)
        }

    /** Total time a finite phase covers: its billing period × its cycle count. */
    fun lengthOf(phase: PhaseSnapshot): Period? =
        parse(phase.billingPeriod)?.multipliedBy(maxOf(1, phase.cycleCount))

    /**
     * One option per monthly / yearly auto-renewing base plan, yearly first.
     * Within a base plan the longest free trial wins, then an intro price,
     * then the base plan itself. Installment plans, prepaid plans, other
     * billing periods and offers tagged `hidden` / `winback` are ignored.
     */
    fun planOptions(offers: List<OfferSnapshot>): List<PlanOption> =
        offers.groupBy { it.basePlanId }.values
            .mapNotNull { group ->
                val base = group.firstOrNull { it.offerId == null }?.takeIf(::usable) ?: return@mapNotNull null
                val baseOption = optionOf(base) ?: return@mapNotNull null
                val offersOfPlan = group.filter { it.offerId != null && usable(it) }
                val chosen = offersOfPlan
                    .mapNotNull { o -> trialOf(o)?.let { o to approxDays(it) } }
                    .maxByOrNull { it.second }?.first
                    ?: offersOfPlan.firstOrNull { introOf(it) != null }
                chosen?.let(::optionOf) ?: baseOption
            }
            .sortedBy { it.period != PlanPeriod.YEARLY }

    /** Yearly when offered, else whatever single plan exists. */
    fun defaultChoice(options: List<PlanOption>): PlanOption? =
        options.firstOrNull { it.period == PlanPeriod.YEARLY } ?: options.firstOrNull()

    /**
     * The fresh offer to launch for [chosen], or null when Play no longer
     * returns it on the terms the user was shown (trial, intro, price or
     * period changed), in which case the purchase must not go ahead.
     */
    fun relaunchOffer(fresh: List<OfferSnapshot>, chosen: PlanOption): OfferSnapshot? =
        fresh
            .firstOrNull { it.basePlanId == chosen.basePlanId && it.offerId == chosen.offerId }
            ?.takeIf { optionOf(it)?.let(::termsOf) == termsOf(chosen) }

    /** Recurring price per month, in micros (a yearly price divided by 12). */
    fun monthlyEquivalentMicros(p: PlanOption): Long = when (p.period) {
        PlanPeriod.MONTHLY -> p.recurring.priceMicros
        PlanPeriod.YEARLY -> p.recurring.priceMicros / 12
    }

    /** Whole percent saved by paying yearly instead of 12 × monthly, rounded down; null below 10%. */
    fun savingsPercent(monthly: PlanOption, yearly: PlanOption): Int? {
        if (monthly.period != PlanPeriod.MONTHLY || yearly.period != PlanPeriod.YEARLY) return null
        if (monthly.recurring.currencyCode != yearly.recurring.currencyCode) return null
        val twelveMonths = monthly.recurring.priceMicros * 12
        if (twelveMonths <= 0) return null
        val percent = ((twelveMonths - yearly.recurring.priceMicros) * 100 / twelveMonths).toInt()
        return percent.takeIf { it >= 10 }
    }

    /** The first amount Google Play charges for [p]: the intro price if any, else the recurring price. */
    fun firstCharge(p: PlanOption): PhaseSnapshot = p.intro ?: p.recurring

    /** When a free trial bought at [purchasedAt] ends and the first charge happens. */
    fun trialEnd(purchasedAt: Instant, trial: Period, zone: ZoneId): Instant =
        purchasedAt.atZone(zone).plus(trial).toInstant()

    private fun optionOf(o: OfferSnapshot): PlanOption? {
        val recurring = recurringPhase(o) ?: return null
        val period = periodOf(recurring.billingPeriod) ?: return null
        return PlanOption(
            basePlanId = o.basePlanId,
            offerId = o.offerId,
            offerToken = o.offerToken,
            period = period,
            recurring = recurring,
            trial = trialOf(o),
            intro = introOf(o),
        )
    }

    private fun termsOf(p: PlanOption): PlanOption = p.copy(
        offerToken = "",
        recurring = p.recurring.copy(formattedPrice = ""),
        intro = p.intro?.copy(formattedPrice = ""),
    )

    private fun usable(o: OfferSnapshot): Boolean =
        !o.isInstallment &&
            o.tags.none { it in IGNORED_TAGS } &&
            recurringPhase(o) != null &&
            introOf(o)?.let(::describable) != false

    private fun describable(intro: PhaseSnapshot): Boolean =
        lengthOf(intro) != null &&
            (intro.recurrenceMode == RecurrenceModeCode.NON_RECURRING || periodOf(intro.billingPeriod) != null)

    private fun approxDays(p: Period): Long = p.toTotalMonths() * 31 + p.days

    private fun parse(iso: String): Period? = runCatching { Period.parse(iso) }.getOrNull()
}
