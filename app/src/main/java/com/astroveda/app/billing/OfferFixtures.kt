package com.astroveda.app.billing

/**
 * The plan setup the 1.1 listing ships with (monthly ₹199; yearly ₹999 with
 * a 7-day free trial for new subscribers). Debug builds show it instead of
 * querying Play, and the catalog tests build on it.
 */
internal object OfferFixtures {

    val monthly = OfferSnapshot(
        basePlanId = "monthly",
        offerId = null,
        offerToken = "fixture-monthly",
        tags = emptyList(),
        phases = listOf(recurring(199_000_000L, "₹199", "P1M")),
    )

    val yearly = OfferSnapshot(
        basePlanId = "yearly",
        offerId = null,
        offerToken = "fixture-yearly",
        tags = emptyList(),
        phases = listOf(recurring(999_000_000L, "₹999", "P1Y")),
    )

    val yearlyTrial = OfferSnapshot(
        basePlanId = "yearly",
        offerId = "trial-7d",
        offerToken = "fixture-yearly-trial",
        tags = listOf("trial"),
        phases = listOf(free("P7D"), recurring(999_000_000L, "₹999", "P1Y")),
    )

    val debugCatalog: List<OfferSnapshot> = listOf(monthly, yearly, yearlyTrial)

    fun recurring(micros: Long, formatted: String, period: String, currency: String = "INR") =
        PhaseSnapshot(micros, currency, formatted, period, 0, RecurrenceModeCode.INFINITE_RECURRING)

    fun free(period: String, cycles: Int = 1) =
        PhaseSnapshot(0L, "INR", "Free", period, cycles, RecurrenceModeCode.FINITE_RECURRING)
}
