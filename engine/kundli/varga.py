"""Divisional (Varga) chart — D9 Navamsa and D10 Dasamsa sign computation.

Python reference implementation. These formulas are the classical Parasari rules
that the Kotlin Varga.kt implements. The golden-test pipeline runs this reference
independently, exports results to JSON, and the Kotlin JUnit tests assert that
Kotlin's output matches these values.

# D9 — Navamsa
Each 30° rashi is split into 9 equal parts of 30/9 ≈ 3°20' each. The starting
sign of the navamsa count depends on the source sign's element:
  - Movable (chara)     Aries, Cancer, Libra, Capricorn  (s % 3 == 0) → start = s
  - Fixed   (sthira)   Taurus, Leo, Scorpio, Aquarius    (s % 3 == 1) → start = (s + 8) % 12
  - Dual    (dvisvabhava) Gemini, Virgo, Sag, Pisces     (s % 3 == 2) → start = (s + 4) % 12
navamsaSign = (start + part) mod 12, where part = floor(degInSign / (30/9))

# D10 — Dasamsa
Each 30° rashi is split into 10 equal parts of 3° each. The starting sign
depends on the source sign's parity (odd/even in the classical 1-based count,
which maps to even/odd in the 0-based index used here):
  - "Odd" signs  (Aries, Gemini, Leo, Libra, Sag, Aquarius — s % 2 == 0) → start = s
  - "Even" signs (Taurus, Cancer, Virgo, Scorpio, Cap, Pisces — s % 2 == 1) → start = (s + 8) % 12
dasamsaSign = (start + part) mod 12, where part = floor(degInSign / 3)

Both sign-index functions normalize the input longitude into [0, 360) before
computation.
"""

from __future__ import annotations

import math


def _norm360(lon: float) -> float:
    """Normalize longitude into [0, 360)."""
    return lon % 360.0


def _sign_index(lon: float) -> int:
    """Sign index (0..11) for a normalized longitude."""
    return int(lon // 30.0)


def navamsa_sign_index(longitude: float) -> int:
    """Return the D9 Navamsa sign index (0..11) for a sidereal longitude.

    Mirrors Varga.navamsaSignIndex(Double) in Varga.kt exactly.

    Sign-index guide (0-based):
        0 Aries   1 Taurus  2 Gemini  3 Cancer   4 Leo      5 Virgo
        6 Libra   7 Scorpio 8 Sag     9 Capricorn 10 Aquarius 11 Pisces

    Element classes (s = sign index):
        s % 3 == 0 → movable (Aries, Cancer, Libra, Capricorn)  → start = s
        s % 3 == 1 → fixed   (Taurus, Leo, Scorpio, Aquarius)   → start = (s + 8) % 12
        s % 3 == 2 → dual    (Gemini, Virgo, Sag, Pisces)       → start = (s + 4) % 12
    """
    lon = _norm360(longitude)
    s = _sign_index(lon)
    deg_in_sign = lon - s * 30.0
    arc = 30.0 / 9.0  # ≈ 3.333...
    part = min(int(math.floor(deg_in_sign / arc)), 8)  # clamp to 0..8

    remainder = s % 3
    if remainder == 0:     # movable
        start = s
    elif remainder == 1:   # fixed
        start = (s + 8) % 12
    else:                  # dual
        start = (s + 4) % 12

    return (start + part) % 12


def dasamsa_sign_index(longitude: float) -> int:
    """Return the D10 Dasamsa sign index (0..11) for a sidereal longitude.

    Mirrors Varga.dasamsaSignIndex(Double) in Varga.kt exactly.

    Parity rule (s = 0-based sign index):
        s % 2 == 0 → "odd"  sign (1st, 3rd, … in 1-based) → start = s
        s % 2 == 1 → "even" sign (2nd, 4th, … in 1-based) → start = (s + 8) % 12
    """
    lon = _norm360(longitude)
    s = _sign_index(lon)
    deg_in_sign = lon - s * 30.0
    part = min(int(math.floor(deg_in_sign / 3.0)), 9)  # clamp to 0..9

    if s % 2 == 0:   # odd signs in classical (1-based) count
        start = s
    else:             # even signs in classical (1-based) count
        start = (s + 8) % 12

    return (start + part) % 12
