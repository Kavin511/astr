package com.astroveda.core

/** English score phrases — the source other languages translate from. */
val EN_SCORE_PHRASES = ScorePhrases(
    areaHeading = mapOf(
        LifeArea.OVERALL to "Overall",
        LifeArea.LOVE to "Love & Relationships",
        LifeArea.CAREER to "Career & Work",
        LifeArea.HEALTH to "Health & Energy",
        LifeArea.MONEY to "Money & Finances",
    ),
    bandLine = mapOf(
        LifeArea.OVERALL to mapOf(
            Band.FAVOURABLE to "The overall current is with you. Use it to start what matters and move decisions forward.",
            Band.MIXED to "A mixed but workable spell: some things flow, others need a second push. Prioritise, and don't force what isn't ready.",
            Band.CAREFUL to "A slower, more demanding spell. Keep plans simple, double-check important steps and give yourself extra time.",
        ),
        LifeArea.LOVE to mapOf(
            Band.FAVOURABLE to "Warmth comes easily in your relationships. Reach out, plan time together or say what has been on your mind.",
            Band.MIXED to "Feelings may run hot and cold. Listen more than you speak, and let small gestures do the work.",
            Band.CAREFUL to "Sensitivities run high and misunderstandings come easily. Pause before reacting, and avoid big relationship decisions in the heat of the moment.",
        ),
        LifeArea.CAREER to mapOf(
            Band.FAVOURABLE to "Your effort at work is likely to be noticed. Pitch ideas, ask for what you need and take the lead where you can.",
            Band.MIXED to "Progress at work comes in steps rather than leaps. Finish what is open before taking on more.",
            Band.CAREFUL to "Work may bring delays or friction with others. Keep a low profile, put things in writing and avoid hasty commitments.",
        ),
        LifeArea.HEALTH to mapOf(
            Band.FAVOURABLE to "Energy and resilience are good. A fine time to build a healthy habit or become more active.",
            Band.MIXED to "Your energy may rise and dip. Keep regular meals and sleep, and don't overcommit your time.",
            Band.CAREFUL to "You may tire more easily than usual. Rest well, eat simply and don't ignore small signals from your body.",
        ),
        LifeArea.MONEY to mapOf(
            Band.FAVOURABLE to "Money matters are well supported. A good time to plan, save or pursue a gain you have been working towards.",
            Band.MIXED to "Money comes and goes in equal measure. Stick to your budget and compare carefully before you buy.",
            Band.CAREFUL to "Finances need caution. Avoid lending, speculation and impulse purchases, and keep some reserve aside.",
        ),
    ),
    why = mapOf(
        FactorKind.TRANSIT_GOOD to "Transiting {planet} is in your {ord} house from the Moon, which supports this area.",
        FactorKind.TRANSIT_HARD to "Transiting {planet} is in your {ord} house from the Moon, which calls for care in this area.",
        FactorKind.DASHA_SUPPORT to "Your {planet} Mahadasha is running, and it directly activates this area.",
        FactorKind.ANTAR_SUPPORT to "The {planet} sub-period (antardasha) now running gives this area extra support.",
        FactorKind.DASHA_DUSTHANA to "Your Mahadasha lord {planet} sits in a difficult house (dusthana) of your birth chart, so this period asks for patience.",
        FactorKind.LORD_STRONG to "{planet}, ruler of your {ord} house, is strong in your birth chart (exalted or in its own sign).",
        FactorKind.LORD_WEAK to "{planet}, ruler of your {ord} house, is debilitated in your birth chart, so results here come through steady effort.",
        FactorKind.LORD_WELL_PLACED to "{planet}, ruler of your {ord} house, sits in an angle or trine (kendra or trikona) of your birth chart — a supportive position.",
        FactorKind.LORD_DUSTHANA to "{planet}, ruler of your {ord} house, sits in a difficult house (dusthana) of your birth chart, so progress here can be slower.",
        FactorKind.BENEFIC_ASPECT to "{planet} casts a supportive aspect (drishti) on your {ord} house.",
        FactorKind.MALEFIC_ASPECT to "{planet} casts a testing aspect (drishti) on your {ord} house.",
        FactorKind.KARAKA_STRONG to "{planet}, the natural significator (karaka) of this area, is strong in your birth chart.",
        FactorKind.KARAKA_WEAK to "{planet}, the natural significator (karaka) of this area, is debilitated in your birth chart.",
    ),
    whyBalanced = "No single factor dominates; this area rests on the overall balance of your chart.",
    driverAlso = "Transiting {planet} also moves through your {ord} house from the Moon ({area}), adding its colour to this period.",
    practice = "A helpful practice: {rem}.",
)
