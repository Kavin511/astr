"""Tamil 10-porutham (thirumana porutham) marriage matching — independent reference.

Golden oracle for the on-device port. Inputs per person are the Moon's
nakshatra (0 Ashwini .. 26 Revati) and Moon sign (0 Mesha .. 11 Meena), same
indexing as constants.py. All counts run from the bride to the groom,
inclusive: star count c = (groom - bride) mod 27 + 1, sign count likewise mod 12.

Each porutham is "MATCH", "PARTIAL" or "NO". The house rules for Dina, Gana,
Mahendra, Stree Deergha, Rasi and Rasi Adhipati scoring are product choices
given in the brief; the tables come from these published sources:

- Gana, yoni, rajju, vedha by nakshatra: findyourfate.com/indianastro/10porutham.htm;
  tamil.oneindia.com/porutham/{gana,yoni,vedha}-porutham-tamil.html;
  hindutone.com (10 poruthams explainer) for rajju and vedha.
- Vasya: astroved.com/articles/vasiya-porutham-in-tamil and
  tamil.oneindia.com/porutham/vasya-porutham-tamil.html (identical lists).
  Variant seen (astroved.com/articles/vasya-porutham, the classical
  North-Indian vashya list): Leo->Libra, Virgo->Gemini+Pisces,
  Libra->Capricorn, Aquarius->Aries, Capricorn->Aquarius+Aries. Not used.
- Natural friendship: Brihat Parashara Hora Shastra ch. 3 (naisargika maitri),
  as tabulated by onlinejyotish.com (graha maitri kootam).
"""

from __future__ import annotations

from dataclasses import dataclass

MATCH = "MATCH"
PARTIAL = "PARTIAL"
NO = "NO"

PORUTHAM_NAMES = [
    "Dina", "Gana", "Mahendra", "Stree Deergha", "Yoni",
    "Rasi", "Rasi Adhipati", "Vasya", "Rajju", "Vedha",
]

# --- Dina ------------------------------------------------------------------
# Same-star pairs that are acceptable (c == 1).
DINA_SAME_STAR_OK = {3, 5, 9, 12, 15, 21, 26}  # Rohini Ardra Magha Hasta Vishakha Shravana Revati

# --- Gana ------------------------------------------------------------------
DEVA, MANUSHYA, RAKSHASA = "Deva", "Manushya", "Rakshasa"
GANA = [
    DEVA,      # 0 Ashwini
    MANUSHYA,  # 1 Bharani
    RAKSHASA,  # 2 Krittika
    MANUSHYA,  # 3 Rohini
    DEVA,      # 4 Mrigashira
    MANUSHYA,  # 5 Ardra
    DEVA,      # 6 Punarvasu
    DEVA,      # 7 Pushya
    RAKSHASA,  # 8 Ashlesha
    RAKSHASA,  # 9 Magha
    MANUSHYA,  # 10 Purva Phalguni
    MANUSHYA,  # 11 Uttara Phalguni
    DEVA,      # 12 Hasta
    RAKSHASA,  # 13 Chitra
    DEVA,      # 14 Swati
    RAKSHASA,  # 15 Vishakha
    DEVA,      # 16 Anuradha
    RAKSHASA,  # 17 Jyeshtha
    RAKSHASA,  # 18 Mula
    MANUSHYA,  # 19 Purva Ashadha
    MANUSHYA,  # 20 Uttara Ashadha
    DEVA,      # 21 Shravana
    RAKSHASA,  # 22 Dhanishta
    RAKSHASA,  # 23 Shatabhisha
    MANUSHYA,  # 24 Purva Bhadrapada
    MANUSHYA,  # 25 Uttara Bhadrapada
    DEVA,      # 26 Revati
]

# --- Mahendra --------------------------------------------------------------
MAHENDRA_COUNTS = {4, 7, 10, 13, 16, 19, 22, 25}

# --- Yoni ------------------------------------------------------------------
YONI = [
    "Horse",     # 0 Ashwini
    "Elephant",  # 1 Bharani
    "Sheep",     # 2 Krittika
    "Serpent",   # 3 Rohini
    "Serpent",   # 4 Mrigashira
    "Dog",       # 5 Ardra
    "Cat",       # 6 Punarvasu
    "Sheep",     # 7 Pushya
    "Cat",       # 8 Ashlesha
    "Rat",       # 9 Magha
    "Rat",       # 10 Purva Phalguni
    "Cow",       # 11 Uttara Phalguni
    "Buffalo",   # 12 Hasta
    "Tiger",     # 13 Chitra
    "Buffalo",   # 14 Swati
    "Tiger",     # 15 Vishakha
    "Deer",      # 16 Anuradha
    "Deer",      # 17 Jyeshtha
    "Dog",       # 18 Mula
    "Monkey",    # 19 Purva Ashadha
    "Mongoose",  # 20 Uttara Ashadha
    "Monkey",    # 21 Shravana
    "Lion",      # 22 Dhanishta
    "Horse",     # 23 Shatabhisha
    "Lion",      # 24 Purva Bhadrapada
    "Cow",       # 25 Uttara Bhadrapada
    "Elephant",  # 26 Revati
]

YONI_ENEMIES = {
    frozenset(p) for p in [
        ("Horse", "Buffalo"), ("Elephant", "Lion"), ("Sheep", "Monkey"),
        ("Serpent", "Mongoose"), ("Dog", "Deer"), ("Cat", "Rat"),
        ("Cow", "Tiger"),
    ]
}

# --- Rasi Adhipati ---------------------------------------------------------
SUN, MOON, MARS, MERCURY, JUPITER, VENUS, SATURN = (
    "Sun", "Moon", "Mars", "Mercury", "Jupiter", "Venus", "Saturn")

RASI_LORD = [MARS, VENUS, MERCURY, MOON, SUN, MERCURY,
             VENUS, MARS, JUPITER, SATURN, SATURN, JUPITER]

FRIEND, NEUTRAL, ENEMY = "friend", "neutral", "enemy"

# Naisargika maitri (BPHS): planet -> (friends, enemies); the rest are neutral.
_NATURAL = {
    SUN:     ({MOON, MARS, JUPITER}, {VENUS, SATURN}),
    MOON:    ({SUN, MERCURY}, set()),
    MARS:    ({SUN, MOON, JUPITER}, {MERCURY}),
    MERCURY: ({SUN, VENUS}, {MOON}),
    JUPITER: ({SUN, MOON, MARS}, {MERCURY, VENUS}),
    VENUS:   ({MERCURY, SATURN}, {SUN, MOON}),
    SATURN:  ({MERCURY, VENUS}, {SUN, MOON, MARS}),
}


def natural_relation(planet: str, other: str) -> str:
    friends, enemies = _NATURAL[planet]
    if other in friends:
        return FRIEND
    if other in enemies:
        return ENEMY
    return NEUTRAL


# --- Vasya -----------------------------------------------------------------
# Bride's sign -> groom's signs that are vasya to it (Tamil list).
VASYA = {
    0: {4, 7},    # Mesha: Simha, Vrischika
    1: {3, 6},    # Vrishabha: Karka, Tula
    2: {5},       # Mithuna: Kanya
    3: {7, 8},    # Karka: Vrischika, Dhanu
    4: {9},       # Simha: Makara
    5: {1, 11},   # Kanya: Vrishabha, Meena
    6: {9},       # Tula: Makara
    7: {3, 5},    # Vrischika: Karka, Kanya
    8: {11},      # Dhanu: Meena
    9: {10},      # Makara: Kumbha
    10: {11},     # Kumbha: Meena
    11: {9},      # Meena: Makara
}

# --- Rajju -----------------------------------------------------------------
SIRO, KANTA, NABHI, KATI, PADA = "Siro", "Kanta", "Nabhi", "Kati", "Pada"
RAJJU_GROUPS = {
    SIRO:  {4, 13, 22},                 # Mrigashira Chitra Dhanishta
    KANTA: {3, 5, 12, 14, 21, 23},      # Rohini Ardra Hasta Swati Shravana Shatabhisha
    NABHI: {2, 6, 11, 15, 20, 24},      # Krittika Punarvasu U.Phalguni Vishakha U.Ashadha P.Bhadrapada
    KATI:  {1, 7, 10, 16, 19, 25},      # Bharani Pushya P.Phalguni Anuradha P.Ashadha U.Bhadrapada
    PADA:  {0, 8, 9, 17, 18, 26},       # Ashwini Ashlesha Magha Jyeshtha Mula Revati
}
RAJJU = [next(name for name, stars in RAJJU_GROUPS.items() if n in stars)
         for n in range(27)]

# --- Vedha -----------------------------------------------------------------
VEDHA_PAIRS = {
    frozenset(p) for p in [
        (0, 17),   # Ashwini - Jyeshtha
        (1, 16),   # Bharani - Anuradha
        (2, 15),   # Krittika - Vishakha
        (3, 14),   # Rohini - Swati
        (5, 21),   # Ardra - Shravana
        (6, 20),   # Punarvasu - Uttara Ashadha
        (7, 19),   # Pushya - Purva Ashadha
        (8, 18),   # Ashlesha - Mula
        (9, 26),   # Magha - Revati
        (10, 25),  # Purva Phalguni - Uttara Bhadrapada
        (11, 24),  # Uttara Phalguni - Purva Bhadrapada
        (12, 23),  # Hasta - Shatabhisha
        (4, 13), (4, 22), (13, 22),  # Mrigashira - Chitra - Dhanishta
    ]
}


# --- Poruthams -------------------------------------------------------------

def star_count(bride_nak: int, groom_nak: int) -> int:
    return (groom_nak - bride_nak) % 27 + 1


def sign_count(bride_sign: int, groom_sign: int) -> int:
    return (groom_sign - bride_sign) % 12 + 1


def dina(bn: int, gn: int) -> str:
    c = star_count(bn, gn)
    if c == 1:
        return MATCH if bn in DINA_SAME_STAR_OK else PARTIAL
    return MATCH if c % 9 in (0, 2, 4, 6, 8) else NO


def gana(bn: int, gn: int) -> str:
    b, g = GANA[bn], GANA[gn]
    if b == g:
        return MATCH
    if RAKSHASA in (b, g):
        return NO
    return MATCH if (b, g) == (DEVA, MANUSHYA) else PARTIAL


def mahendra(bn: int, gn: int) -> str:
    return MATCH if star_count(bn, gn) in MAHENDRA_COUNTS else NO


def stree_deergha(bn: int, gn: int) -> str:
    c = star_count(bn, gn)
    if c > 13:
        return MATCH
    if c >= 8:
        return PARTIAL
    return NO


def yoni(bn: int, gn: int) -> str:
    return NO if frozenset((YONI[bn], YONI[gn])) in YONI_ENEMIES else MATCH


def rasi(bs: int, gs: int) -> str:
    d = sign_count(bs, gs)
    if d in (1, 7, 9, 10, 11):
        return MATCH
    return NO


def rasi_adhipati(bs: int, gs: int) -> str:
    a, b = RASI_LORD[bs], RASI_LORD[gs]
    if a == b:
        return MATCH
    views = {natural_relation(a, b), natural_relation(b, a)}
    if ENEMY in views:
        return NO
    if FRIEND in views:
        return MATCH
    return PARTIAL


def vasya(bs: int, gs: int) -> str:
    if bs == gs or gs in VASYA[bs] or bs in VASYA[gs]:
        return MATCH
    return NO


def rajju(bn: int, gn: int) -> str:
    return NO if RAJJU[bn] == RAJJU[gn] else MATCH


def vedha(bn: int, gn: int) -> str:
    return NO if frozenset((bn, gn)) in VEDHA_PAIRS else MATCH


@dataclass(frozen=True)
class PoruthamResult:
    results: dict[str, str]
    bride_rajju: str
    groom_rajju: str

    @property
    def matches(self) -> int:
        return sum(1 for r in self.results.values() if r == MATCH)

    @property
    def partials(self) -> int:
        return sum(1 for r in self.results.values() if r == PARTIAL)

    @property
    def blocked(self) -> bool:
        return self.results["Rajju"] == NO or self.results["Vedha"] == NO


def compute_porutham(bride_nak: int, bride_sign: int,
                     groom_nak: int, groom_sign: int) -> PoruthamResult:
    bn, bs, gn, gs = bride_nak, bride_sign, groom_nak, groom_sign
    results = {
        "Dina": dina(bn, gn),
        "Gana": gana(bn, gn),
        "Mahendra": mahendra(bn, gn),
        "Stree Deergha": stree_deergha(bn, gn),
        "Yoni": yoni(bn, gn),
        "Rasi": rasi(bs, gs),
        "Rasi Adhipati": rasi_adhipati(bs, gs),
        "Vasya": vasya(bs, gs),
        "Rajju": rajju(bn, gn),
        "Vedha": vedha(bn, gn),
    }
    return PoruthamResult(results, RAJJU[bn], RAJJU[gn])
