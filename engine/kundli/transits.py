"""Transit analysis — Python reference for Transits.kt.

Pure arithmetic; no ephemeris dependency. Given:
  - natal_moon_sign_index: the sign index (0..11) of the Moon at birth
  - transit_longitudes: dict mapping planet display name to sidereal longitude

Produces:
  - For each planet: its transit sign index and house-from-Moon (1..12)
  - Sade Sati phase for Saturn: RISING / PEAK / SETTING / NONE
  - Human-readable notes matching the Kotlin implementation's wording

This module is the ground-truth companion to Transits.kt. The golden-export
script (export_transit_golden.py) calls these functions and writes the results
to JSON; the Kotlin JUnit TransitsGoldenTest.kt then asserts that Transits.kt
matches those values.

Classical rules implemented here (audit against Transits.kt):
  - sign_index_of:   floor(longitude / 30), clamped to [0, 11]
  - house_from_moon: ((transitSign - moonSign + 12) % 12) + 1
  - Sade Sati:       house 12 → RISING, house 1 → PEAK, house 2 → SETTING, else NONE
"""

from __future__ import annotations

from dataclasses import dataclass

from . import constants as C

# ---------------------------------------------------------------------------
# Sade Sati phase strings — must match the Kotlin enum name strings exactly.
# ---------------------------------------------------------------------------
SADE_SATI_NONE = "NONE"
SADE_SATI_RISING = "RISING"
SADE_SATI_PEAK = "PEAK"
SADE_SATI_SETTING = "SETTING"


def sign_index_of(longitude: float) -> int:
    """Convert a sidereal longitude (0..360) to a sign index (0..11).

    Mirrors Transits.signIndexOf(): (longitude / 30).toInt().coerceIn(0, 11)
    """
    return max(0, min(11, int(longitude / 30.0)))


def house_from_moon(transit_sign_index: int, moon_sign_index: int) -> int:
    """Whole-sign house (1..12) of a transit sign relative to the natal Moon sign.

    Mirrors Transits.houseFromMoon():
        ((transitSignIndex - moonSignIndex + 12) % 12) + 1
    """
    return ((transit_sign_index - moon_sign_index + 12) % 12) + 1


def _sade_sati_phase(saturn_house: int) -> str:
    """Sade Sati phase string from Saturn's house-from-Moon."""
    if saturn_house == 12:
        return SADE_SATI_RISING
    elif saturn_house == 1:
        return SADE_SATI_PEAK
    elif saturn_house == 2:
        return SADE_SATI_SETTING
    else:
        return SADE_SATI_NONE


def _saturn_transit_note(house: int, sign: str) -> str:
    """Note string matching Transits.saturnTransitNote() in Kotlin."""
    notes = {
        1:  f"Saturn transiting {sign}, your 1st from Moon — restructuring of self and identity.",
        2:  f"Saturn transiting {sign}, your 2nd from Moon — review spending and communication.",
        3:  f"Saturn in your 3rd from Moon — sustained effort on skills and short journeys.",
        4:  f"Saturn in your 4th from Moon — domestic responsibilities and property matters.",
        5:  f"Saturn in your 5th from Moon — disciplined approach to children and creativity.",
        6:  f"Saturn in your 6th from Moon — excellent for health routines and defeating obstacles.",
        7:  f"Saturn in your 7th from Moon — seriousness in partnerships and business dealings.",
        8:  f"Saturn in your 8th from Moon — transformation; handle joint finances carefully.",
        9:  f"Saturn in your 9th from Moon — testing of beliefs, travel plans may be delayed.",
        10: f"Saturn in your 10th from Moon — hard work brings lasting career advancement.",
        11: f"Saturn in your 11th from Moon — slow but steady gains through networks.",
        12: f"Saturn transiting {sign}, your 12th from Moon — retreat, spiritual focus, hidden costs.",
    }
    return notes.get(house, f"Saturn transiting {sign}.")


def _jupiter_transit_note(house: int, sign: str) -> str:
    """Note string matching Transits.jupiterTransitNote() in Kotlin."""
    notes = {
        1:  f"Jupiter transiting {sign}, your 1st from Moon — a year of personal growth and optimism.",
        2:  f"Jupiter in your 2nd from Moon — financial expansion and family blessings.",
        3:  f"Jupiter in your 3rd from Moon — opportunities through siblings and short travel.",
        4:  f"Jupiter in your 4th from Moon — home comforts improve; spiritual foundation strengthened.",
        5:  f"Jupiter transiting your 5th from Moon — creative peak; favourable for children and romance.",
        6:  f"Jupiter in your 6th from Moon — health and service matters; watch overconfidence.",
        7:  f"Jupiter in your 7th from Moon — expansion through partnerships; good for marriage.",
        8:  f"Jupiter in your 8th from Moon — gains through legacy, inheritance, or research.",
        9:  f"Jupiter in your 9th from Moon — highly auspicious; philosophy, higher study, and travel.",
        10: f"Jupiter in your 10th from Moon — career growth and recognition; act on ambitions.",
        11: f"Jupiter transiting your 11th from Moon — peak period for gains, friendships, and goals.",
        12: f"Jupiter in your 12th from Moon — spiritual retreat; overseas opportunities possible.",
    }
    return notes.get(house, f"Jupiter transiting {sign}.")


def _sade_sati_note(phase: str, saturn_sign: str) -> str:
    """Sade Sati descriptive note matching Kotlin's sadeSatiNote."""
    if phase == SADE_SATI_RISING:
        return (
            f"Sade Sati Rising — Saturn transiting {saturn_sign}, your 12th from Moon. "
            "A period calling for patience and inner preparation."
        )
    elif phase == SADE_SATI_PEAK:
        return (
            f"Sade Sati Peak — Saturn transiting {saturn_sign}, your 1st from Moon. "
            "The most intense phase; discipline and perseverance are key."
        )
    elif phase == SADE_SATI_SETTING:
        return (
            f"Sade Sati Setting — Saturn transiting {saturn_sign}, your 2nd from Moon. "
            "Relief is near; consolidate gains and watch speech/finances."
        )
    else:
        return ""


@dataclass
class TransitHit:
    planet: str
    transit_sign: str
    house_from_moon: int
    note: str


@dataclass
class TransitReport:
    natal_moon_sign_index: int
    sade_sati: str          # one of SADE_SATI_* constants
    sade_sati_note: str
    hits: list              # list[dict] — serialised TransitHit


def report(natal_moon_sign_index: int, transit_longitudes: dict) -> TransitReport:
    """Compute a transit report, mirroring Transits.report() in Kotlin.

    Args:
        natal_moon_sign_index: 0-based sign index of the natal Moon (0..11).
        transit_longitudes: dict of planet display name → sidereal longitude.
                            Recognized keys: "Saturn", "Jupiter".
                            Unknown keys are ignored; missing keys produce no hit.

    Returns a TransitReport with sade_sati phase, sade_sati_note, and hits list.
    The hits list preserves insertion order: Saturn first (if present), then Jupiter.
    """
    hits: list[TransitHit] = []

    # --- Saturn ---
    saturn_lon = transit_longitudes.get("Saturn")
    sade_sati: str
    sade_sati_note: str
    if saturn_lon is not None:
        saturn_sign_index = sign_index_of(saturn_lon)
        saturn_house = house_from_moon(saturn_sign_index, natal_moon_sign_index)
        saturn_sign = C.SIGNS_EN[saturn_sign_index]

        sade_sati = _sade_sati_phase(saturn_house)
        sade_sati_note = _sade_sati_note(sade_sati, saturn_sign)

        saturn_note = _saturn_transit_note(saturn_house, saturn_sign)
        hits.append(TransitHit("Saturn", saturn_sign, saturn_house, saturn_note))
    else:
        sade_sati = SADE_SATI_NONE
        sade_sati_note = ""

    # --- Jupiter ---
    jupiter_lon = transit_longitudes.get("Jupiter")
    if jupiter_lon is not None:
        jupiter_sign_index = sign_index_of(jupiter_lon)
        jupiter_house = house_from_moon(jupiter_sign_index, natal_moon_sign_index)
        jupiter_sign = C.SIGNS_EN[jupiter_sign_index]
        jupiter_note = _jupiter_transit_note(jupiter_house, jupiter_sign)
        hits.append(TransitHit("Jupiter", jupiter_sign, jupiter_house, jupiter_note))

    return TransitReport(
        natal_moon_sign_index=natal_moon_sign_index,
        sade_sati=sade_sati,
        sade_sati_note=sade_sati_note,
        hits=hits,
    )


def report_to_dict(r: TransitReport) -> dict:
    return {
        "natal_moon_sign_index": r.natal_moon_sign_index,
        "sade_sati": r.sade_sati,
        "sade_sati_note": r.sade_sati_note,
        "hits": [
            {
                "planet": h.planet,
                "transit_sign": h.transit_sign,
                "house_from_moon": h.house_from_moon,
                "note": h.note,
            }
            for h in r.hits
        ],
    }
