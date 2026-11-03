package com.astroveda.core

/**
 * Localizable phrases for scored readings. Unlike [Phrases] no field has an
 * English default, so a language pack that misses one does not compile;
 * ScorePhrasesParityTest checks map keys and placeholders across packs.
 */
data class ScorePhrases(
    /** Section heading per life area. */
    val areaHeading: Map<LifeArea, String>,
    /** Assessment plus practical advice for every area and band. */
    val bandLine: Map<LifeArea, Map<Band, String>>,
    /** Why-line template per factor kind: {planet}, and {ord} for house-based kinds. */
    val why: Map<FactorKind, String>,
    /** Why-line when no factor stands out. */
    val whyBalanced: String,
    /** A secondary period driver's transit: {planet}{ord}{area}. */
    val driverAlso: String,
    /** A remedy suggestion for a careful area: {rem}. */
    val practice: String,
)

/** Resolve the score phrase pack for a language code ("en","hi","bn",…). Falls back to English. */
fun scorePhrasesFor(lang: String): ScorePhrases = when (lang.lowercase()) {
    "hi" -> HI_SCORE_PHRASES
    "bn" -> BN_SCORE_PHRASES
    "te" -> TE_SCORE_PHRASES
    "mr" -> MR_SCORE_PHRASES
    "ta" -> TA_SCORE_PHRASES
    "kn" -> KN_SCORE_PHRASES
    "pa" -> PA_SCORE_PHRASES
    "gu" -> GU_SCORE_PHRASES
    "ml" -> ML_SCORE_PHRASES
    "or" -> OR_SCORE_PHRASES
    else -> EN_SCORE_PHRASES
}
