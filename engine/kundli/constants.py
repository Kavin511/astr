"""Vedic astrology constants.

These are fixed definitions — the 12 rashis, 27 nakshatras, and the graha set.
Nothing here is a tunable config; the tunable trust-critical settings (ayanamsa,
node type, house system) live in engine.py so there is exactly one place to audit
them.
"""

import swisseph as swe

# --- Rashis (zodiac signs), index 0..11 ------------------------------------
# Sidereal signs. Index = floor(sidereal_longitude / 30).
SIGNS = [
    "Mesha",       # Aries
    "Vrishabha",   # Taurus
    "Mithuna",     # Gemini
    "Karka",       # Cancer
    "Simha",       # Leo
    "Kanya",       # Virgo
    "Tula",        # Libra
    "Vrishchika",  # Scorpio
    "Dhanu",       # Sagittarius
    "Makara",      # Capricorn
    "Kumbha",      # Aquarius
    "Meena",       # Pisces
]

SIGNS_EN = [
    "Aries", "Taurus", "Gemini", "Cancer", "Leo", "Virgo",
    "Libra", "Scorpio", "Sagittarius", "Capricorn", "Aquarius", "Pisces",
]

# --- Nakshatras (27 lunar mansions), index 0..26 ---------------------------
# Each spans 13°20' = 13.333.. degrees. Index = floor(longitude / (360/27)).
# Each nakshatra has 4 padas of 3°20' each.
NAKSHATRA_ARC = 360.0 / 27.0          # 13.3333...
PADA_ARC = NAKSHATRA_ARC / 4.0        # 3.3333...

NAKSHATRAS = [
    "Ashwini", "Bharani", "Krittika", "Rohini", "Mrigashira", "Ardra",
    "Punarvasu", "Pushya", "Ashlesha", "Magha", "Purva Phalguni",
    "Uttara Phalguni", "Hasta", "Chitra", "Swati", "Vishakha", "Anuradha",
    "Jyeshtha", "Mula", "Purva Ashadha", "Uttara Ashadha", "Shravana",
    "Dhanishta", "Shatabhisha", "Purva Bhadrapada", "Uttara Bhadrapada",
    "Revati",
]

# Vimshottari dasha lords, one per nakshatra, repeating every 9.
# Needed later for the dasha module; cheap to expose now.
NAKSHATRA_LORDS = [
    "Ketu", "Venus", "Sun", "Moon", "Mars", "Rahu", "Jupiter", "Saturn",
    "Mercury",
]

# --- Grahas (planets) ------------------------------------------------------
# The 9 grahas. Rahu/Ketu are the lunar nodes; Ketu is derived as Rahu + 180.
# NOTE: MEAN node is used for Rahu (see engine.py rationale) — this matches the
# convention used by AstroSage and most Indian software.
GRAHAS = [
    ("Sun", swe.SUN),
    ("Moon", swe.MOON),
    ("Mars", swe.MARS),
    ("Mercury", swe.MERCURY),
    ("Jupiter", swe.JUPITER),
    ("Venus", swe.VENUS),
    ("Saturn", swe.SATURN),
    ("Rahu", swe.MEAN_NODE),   # Ketu computed from this + 180
]
