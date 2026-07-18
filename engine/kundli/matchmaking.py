"""Guna Milan (Ashtakoot) matchmaking — 36-point compatibility + Mangal Dosha.

Builds on the kundli engine. Guna Milan is computed from each person's MOON:
the moon's sign (rashi) and the moon's nakshatra. Mangal Dosha is computed from
the Mars house.

============================================================================
CONFIDENCE / VALIDATION NOTE — read before trusting the numbers.
The 8 kootas split into two kinds:

  RULE-BASED (unambiguous, high confidence):
    Varna, Tara, Bhakoot, Nadi

  LOOKUP-MATRIX (published tables vary by vendor — MUST validate vs AstroSage):
    Vashya, Yoni, Graha Maitri, Gana

Every koota's per-point score is exposed so the validation harness can diff it
against AstroSage. Treat a mismatch on a lookup-matrix koota as a table fix, not
an engine bug. This is the same "validate, don't assume" discipline as the
kundli engine's ayanamsa/node config.
============================================================================
"""

from __future__ import annotations

from dataclasses import dataclass

from . import constants as C
from .engine import compute_chart
from .timeutil import BirthInput

# ---------------------------------------------------------------------------
# Koota data tables (indexed to match constants.py: signs 0-11, nakshatras 0-26)
# ---------------------------------------------------------------------------

# --- Varna (max 1) : rank by moon sign element. RULE-BASED. -----------------
# Brahmin(4) water | Kshatriya(3) fire | Vaishya(2) earth | Shudra(1) air
_VARNA_BY_SIGN = {
    0: 3, 4: 3, 8: 3,     # Aries, Leo, Sagittarius  -> Kshatriya
    1: 2, 5: 2, 9: 2,     # Taurus, Virgo, Capricorn -> Vaishya
    2: 1, 6: 1, 10: 1,    # Gemini, Libra, Aquarius  -> Shudra
    3: 4, 7: 4, 11: 4,    # Cancer, Scorpio, Pisces  -> Brahmin
}

# --- Vashya (max 2) : moon-sign group + 5x5 matrix. LOOKUP-MATRIX. ----------
# Groups: 0 Chatushpada(quadruped) 1 Manav(human) 2 Jalchar(water)
#         3 Vanchar(wild) 4 Keeta(insect)
# NOTE: Sagittarius & Capricorn are split-sign in strict texts; whole-sign
# approximation used here — a known validation point.
_VASHYA_GROUP_BY_SIGN = {
    0: 0, 1: 0,           # Aries, Taurus       -> Chatushpada
    2: 1, 5: 1, 6: 1, 10: 1,  # Gemini, Virgo, Libra, Aquarius -> Manav
    3: 2, 11: 2,          # Cancer, Pisces      -> Jalchar
    4: 3,                 # Leo                 -> Vanchar
    7: 4,                 # Scorpio             -> Keeta
    8: 1,                 # Sagittarius (approx)-> Manav
    9: 0,                 # Capricorn (approx)  -> Chatushpada
}
# rows=groom group, cols=bride group
_VASHYA_MATRIX = [
    # Chatush Manav Jalchar Wild  Keeta
    [2.0,    1.0,  1.0,   0.0,  1.0],   # Chatushpada
    [1.0,    2.0,  1.0,   0.0,  1.0],   # Manav
    [1.0,    1.0,  2.0,   1.0,  1.0],   # Jalchar
    [1.0,    0.0,  1.0,   2.0,  1.0],   # Vanchar
    [1.0,    1.0,  1.0,   1.0,  2.0],   # Keeta
]

# --- Tara (max 3) : nakshatra counting. RULE-BASED. -------------------------
_BAD_TARA_REMAINDERS = {3, 5, 7}  # Vipat, Pratyari, Vadha

# --- Yoni (max 4) : nakshatra -> animal, + compatibility matrix. LOOKUP. ----
# 14 yoni animals, index 0-13.
_YONI_ANIMALS = [
    "Horse", "Elephant", "Sheep", "Serpent", "Dog", "Cat", "Rat",
    "Cow", "Buffalo", "Tiger", "Deer", "Monkey", "Mongoose", "Lion",
]
# nakshatra index (0-26) -> yoni animal index
_YONI_BY_NAKSHATRA = [
    0,   # Ashwini      Horse
    1,   # Bharani      Elephant
    2,   # Krittika     Sheep
    3,   # Rohini       Serpent
    3,   # Mrigashira   Serpent
    4,   # Ardra        Dog
    5,   # Punarvasu    Cat
    2,   # Pushya       Sheep
    5,   # Ashlesha     Cat
    6,   # Magha        Rat
    6,   # P.Phalguni   Rat
    7,   # U.Phalguni   Cow
    8,   # Hasta        Buffalo
    9,   # Chitra       Tiger
    8,   # Swati        Buffalo
    9,   # Vishakha     Tiger
    10,  # Anuradha     Deer
    10,  # Jyeshtha     Deer
    4,   # Mula         Dog
    11,  # P.Ashadha    Monkey
    12,  # U.Ashadha    Mongoose
    11,  # Shravana     Monkey
    13,  # Dhanishta    Lion
    0,   # Shatabhisha  Horse
    13,  # P.Bhadrapada Lion
    7,   # U.Bhadrapada Cow
    1,   # Revati       Elephant
]
# 14x14 yoni compatibility (same=4, friendly=3, neutral=2, enemy=1, mortal=0).
# Built from the 7 classical mortal-enemy pairs; other pairs default to neutral.
# LOOKUP-MATRIX — validate the exact off-diagonal values against AstroSage.
_YONI_MORTAL_ENEMIES = [
    (5, 6),    # Cat  - Rat
    (7, 9),    # Cow  - Tiger
    (1, 13),   # Elephant - Lion
    (0, 8),    # Horse - Buffalo
    (4, 10),   # Dog  - Deer
    (3, 12),   # Serpent - Mongoose
    (11, 2),   # Monkey - Sheep
]


def _yoni_score(a: int, b: int) -> float:
    if a == b:
        return 4.0
    pair = (a, b)
    rev = (b, a)
    if pair in _YONI_MORTAL_ENEMIES or rev in _YONI_MORTAL_ENEMIES:
        return 0.0
    return 2.0  # neutral default (friendly=3/enemy=1 refinements: validate)


# --- Graha Maitri (max 5) : moon-sign lords' friendship. LOOKUP-MATRIX. -----
_SIGN_LORD = [
    "Mars", "Venus", "Mercury", "Moon", "Sun", "Mercury",
    "Venus", "Mars", "Jupiter", "Saturn", "Saturn", "Jupiter",
]
# permanent (naisargika) friendship: F=friend, N=neutral, E=enemy
_FRIENDSHIP = {
    "Sun":     {"Moon": "F", "Mars": "F", "Jupiter": "F", "Mercury": "N", "Venus": "E", "Saturn": "E", "Sun": "F"},
    "Moon":    {"Sun": "F", "Mercury": "F", "Mars": "N", "Jupiter": "N", "Venus": "N", "Saturn": "N", "Moon": "F"},
    "Mars":    {"Sun": "F", "Moon": "F", "Jupiter": "F", "Venus": "N", "Saturn": "N", "Mercury": "E", "Mars": "F"},
    "Mercury": {"Sun": "F", "Venus": "F", "Mars": "N", "Jupiter": "N", "Saturn": "N", "Moon": "E", "Mercury": "F"},
    "Jupiter": {"Sun": "F", "Moon": "F", "Mars": "F", "Saturn": "N", "Mercury": "E", "Venus": "E", "Jupiter": "F"},
    "Venus":   {"Mercury": "F", "Saturn": "F", "Mars": "N", "Jupiter": "N", "Sun": "E", "Moon": "E", "Venus": "F"},
    "Saturn":  {"Mercury": "F", "Venus": "F", "Jupiter": "N", "Sun": "E", "Moon": "E", "Mars": "E", "Saturn": "F"},
}
# score by (groom_lord -> bride_lord, bride_lord -> groom_lord) relationship pair
_MAITRI_SCORE = {
    ("F", "F"): 5.0,
    ("F", "N"): 4.0, ("N", "F"): 4.0,
    ("N", "N"): 3.0,
    ("F", "E"): 1.0, ("E", "F"): 1.0,
    ("N", "E"): 0.5, ("E", "N"): 0.5,
    ("E", "E"): 0.0,
}

# --- Gana (max 6) : nakshatra temperament + directional matrix. LOOKUP. -----
# 0 Deva, 1 Manushya, 2 Rakshasa
_GANA_BY_NAKSHATRA = [
    0, 1, 2, 1, 0, 1, 0, 0, 2, 2, 1, 1, 0, 2, 0, 2, 0, 2, 2, 1, 1, 0, 2, 2, 1, 1, 0,
]
# rows=groom gana, cols=bride gana
_GANA_MATRIX = [
    # Deva Manushya Rakshasa
    [6.0, 6.0, 1.0],   # Deva
    [5.0, 6.0, 0.0],   # Manushya
    [1.0, 0.0, 6.0],   # Rakshasa
]

# --- Bhakoot (max 7) : moon-sign axis. RULE-BASED. --------------------------
_BHAKOOT_DOSHA_PAIRS = [frozenset({2, 12}), frozenset({5, 9}), frozenset({6, 8})]

# --- Nadi (max 8) : nakshatra nadi. RULE-BASED. -----------------------------
# 0 Aadi(Vata) 1 Madhya(Pitta) 2 Antya(Kapha)
_NADI_BY_NAKSHATRA = [
    0, 1, 2, 2, 1, 0, 0, 1, 2, 2, 1, 0, 0, 1, 2, 2, 1, 0, 0, 1, 2, 2, 1, 0, 0, 1, 2,
]
_NADI_NAMES = ["Aadi", "Madhya", "Antya"]

MANGLIK_HOUSES = {1, 2, 4, 7, 8, 12}


@dataclass
class KootaResult:
    name: str
    score: float
    max: float
    detail: str


@dataclass
class MangalResult:
    groom_manglik: bool
    bride_manglik: bool
    groom_mars_house: int
    bride_mars_house: int
    verdict: str


@dataclass
class MatchResult:
    total: float
    maximum: float
    kootas: list
    mangal: MangalResult
    verdict: str


def _moon(chart):
    for p in chart.planets:
        if p.name == "Moon":
            return p
    raise ValueError("Moon not found in chart")


def _mars_house(chart) -> int:
    for p in chart.planets:
        if p.name == "Mars":
            return p.house
    raise ValueError("Mars not found in chart")


def _tara_half(from_nak: int, to_nak: int) -> bool:
    """True if auspicious. Count inclusive from->to, remainder mod 9."""
    count = ((to_nak - from_nak) % 27) + 1
    rem = count % 9
    return rem not in _BAD_TARA_REMAINDERS


def _bhakoot(sign_a: int, sign_b: int) -> tuple[float, str]:
    d1 = ((sign_b - sign_a) % 12) + 1
    d2 = ((sign_a - sign_b) % 12) + 1
    if frozenset({d1, d2}) in _BHAKOOT_DOSHA_PAIRS:
        return 0.0, f"dosha (axis {d1}-{d2})"
    return 7.0, f"compatible (axis {d1}-{d2})"


def compute_match(groom: BirthInput, bride: BirthInput) -> MatchResult:
    gc, bc = compute_chart(groom), compute_chart(bride)
    gm, bm = _moon(gc), _moon(bc)
    g_sign, b_sign = gm.sign_index, bm.sign_index
    g_nak, b_nak = gm.nakshatra_index, bm.nakshatra_index

    kootas: list[KootaResult] = []

    # 1. Varna
    gv, bv = _VARNA_BY_SIGN[g_sign], _VARNA_BY_SIGN[b_sign]
    kootas.append(KootaResult("Varna", 1.0 if gv >= bv else 0.0, 1.0,
                              f"groom rank {gv} vs bride rank {bv}"))

    # 2. Vashya
    gg, bg = _VASHYA_GROUP_BY_SIGN[g_sign], _VASHYA_GROUP_BY_SIGN[b_sign]
    kootas.append(KootaResult("Vashya", _VASHYA_MATRIX[gg][bg], 2.0,
                              f"groups {gg}/{bg}"))

    # 3. Tara
    t = (1.5 if _tara_half(g_nak, b_nak) else 0.0) + \
        (1.5 if _tara_half(b_nak, g_nak) else 0.0)
    kootas.append(KootaResult("Tara", t, 3.0, "nakshatra count both ways"))

    # 4. Yoni
    gy, by = _YONI_BY_NAKSHATRA[g_nak], _YONI_BY_NAKSHATRA[b_nak]
    kootas.append(KootaResult(
        "Yoni", _yoni_score(gy, by), 4.0,
        f"{_YONI_ANIMALS[gy]} / {_YONI_ANIMALS[by]}"))

    # 5. Graha Maitri
    gl, bl = _SIGN_LORD[g_sign], _SIGN_LORD[b_sign]
    rel1 = _FRIENDSHIP[gl][bl]
    rel2 = _FRIENDSHIP[bl][gl]
    kootas.append(KootaResult(
        "Graha Maitri", _MAITRI_SCORE[(rel1, rel2)], 5.0,
        f"lords {gl}({rel1}) / {bl}({rel2})"))

    # 6. Gana
    gga, bga = _GANA_BY_NAKSHATRA[g_nak], _GANA_BY_NAKSHATRA[b_nak]
    gana_names = ["Deva", "Manushya", "Rakshasa"]
    kootas.append(KootaResult(
        "Gana", _GANA_MATRIX[gga][bga], 6.0,
        f"{gana_names[gga]} / {gana_names[bga]}"))

    # 7. Bhakoot
    bh_score, bh_detail = _bhakoot(g_sign, b_sign)
    kootas.append(KootaResult("Bhakoot", bh_score, 7.0, bh_detail))

    # 8. Nadi
    gn, bn = _NADI_BY_NAKSHATRA[g_nak], _NADI_BY_NAKSHATRA[b_nak]
    nadi_score = 0.0 if gn == bn else 8.0
    nadi_detail = f"{_NADI_NAMES[gn]} / {_NADI_NAMES[bn]}" + \
                  (" — Nadi dosha" if gn == bn else "")
    kootas.append(KootaResult("Nadi", nadi_score, 8.0, nadi_detail))

    total = sum(k.score for k in kootas)

    # Mangal Dosha (from Lagna house of Mars)
    g_mars, b_mars = _mars_house(gc), _mars_house(bc)
    g_mang = g_mars in MANGLIK_HOUSES
    b_mang = b_mars in MANGLIK_HOUSES
    if g_mang and b_mang:
        mv = "Both manglik — dosha cancelled, compatible."
    elif not g_mang and not b_mang:
        mv = "Neither manglik — no dosha."
    else:
        who = "Groom" if g_mang else "Bride"
        mv = f"{who} manglik, partner not — dosha present, remedies advised."
    mangal = MangalResult(g_mang, b_mang, g_mars, b_mars, mv)

    verdict = _verdict(total)
    return MatchResult(total, 36.0, kootas, mangal, verdict)


def _verdict(total: float) -> str:
    if total < 18:
        return "Not recommended (below 18)"
    if total < 25:
        return "Acceptable / average (18–24)"
    if total < 32:
        return "Good (25–31)"
    return "Excellent (32–36)"


def match_to_dict(m: MatchResult) -> dict:
    return {
        "total": m.total,
        "maximum": m.maximum,
        "verdict": m.verdict,
        "kootas": [
            {"name": k.name, "score": k.score, "max": k.max, "detail": k.detail}
            for k in m.kootas
        ],
        "mangal": {
            "groom_manglik": m.mangal.groom_manglik,
            "bride_manglik": m.mangal.bride_manglik,
            "groom_mars_house": m.mangal.groom_mars_house,
            "bride_mars_house": m.mangal.bride_mars_house,
            "verdict": m.mangal.verdict,
        },
    }
