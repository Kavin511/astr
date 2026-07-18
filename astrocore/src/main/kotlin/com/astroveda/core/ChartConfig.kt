package com.astroveda.core

/**
 * Selectable calculation systems. The default (Lahiri + whole-sign) reproduces
 * the golden-validated behaviour exactly; other options are opt-in.
 *
 * Only the ayanamsa is a pure, correct swap today (it shifts every sidereal
 * longitude). House systems other than whole-sign need cusp logic the engine
 * doesn't compute yet, so [HouseSystem] is kept for the future but only
 * WHOLE_SIGN is wired.
 */
enum class Ayanamsa(val label: String) {
    LAHIRI("Lahiri"),
    RAMAN("Raman"),
    KP("KP (Krishnamurti)"),
}

enum class HouseSystem(val label: String) {
    WHOLE_SIGN("Whole sign"),
}

/** A calculation configuration for a cast. Defaults = the golden-validated setup. */
data class ChartConfig(
    val ayanamsa: Ayanamsa = Ayanamsa.LAHIRI,
    val houseSystem: HouseSystem = HouseSystem.WHOLE_SIGN,
)
