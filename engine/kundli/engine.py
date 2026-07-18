"""Kundli engine — birth data in, Vedic natal chart out.

======================================================================
TRUST-CRITICAL CONFIG — audit this block against incumbents (AstroSage).
Every value below is a deliberate choice; the wrong choice makes the whole
chart look "wrong" to a Vedic user even though the astronomy is correct.
======================================================================
  Ayanamsa   : Lahiri (swe.SIDM_LAHIRI)     -> Indian market standard
  Node type  : MEAN node for Rahu/Ketu        -> matches AstroSage default
  Houses     : Whole-sign (bhava = rashi)     -> standard Vedic convention
  Zodiac     : Sidereal (FLG_SIDEREAL)        -> Vedic, not tropical
  Ephemeris  : Swiss files if present, else Moshier (self-contained fallback)
======================================================================
"""

from __future__ import annotations

from dataclasses import asdict, dataclass

import swisseph as swe

from . import constants as C
from .timeutil import BirthInput, to_julian_day_ut

# --- Locked config ---------------------------------------------------------
AYANAMSA = swe.SIDM_LAHIRI
HOUSE_SYSTEM = b"W"  # whole-sign

# Base calculation flags. FLG_SWIEPH uses Swiss ephemeris data files when
# available; if they are absent, calc_ut falls back and we detect it, retrying
# with Moshier (FLG_MOSEPH) which needs no data files and is arcsecond-accurate
# for modern dates.
_FLAGS_SWIEPH = swe.FLG_SIDEREAL | swe.FLG_SPEED | swe.FLG_SWIEPH
_FLAGS_MOSEPH = swe.FLG_SIDEREAL | swe.FLG_SPEED | swe.FLG_MOSEPH


def _norm360(deg: float) -> float:
    return deg % 360.0


def _sign_index(longitude: float) -> int:
    return int(longitude // 30.0)


def _nakshatra_index(longitude: float) -> int:
    return int(longitude // C.NAKSHATRA_ARC)


def _pada(longitude: float) -> int:
    within = longitude % C.NAKSHATRA_ARC
    return int(within // C.PADA_ARC) + 1


@dataclass
class Placement:
    name: str
    longitude: float          # sidereal ecliptic longitude, 0..360
    sign_index: int           # 0..11
    sign: str                 # rashi name
    sign_en: str
    degrees_in_sign: float    # 0..30
    nakshatra_index: int      # 0..26
    nakshatra: str
    pada: int                 # 1..4
    nakshatra_lord: str
    retrograde: bool
    house: int                # 1..12 (whole-sign, relative to lagna)


@dataclass
class Chart:
    input: dict
    julian_day_ut: float
    ayanamsa: float           # ayanamsa value applied, in degrees
    ephemeris: str            # "swieph" or "moseph" — which source was used
    ascendant: Placement
    planets: list


def _placement(name: str, longitude: float, retro: bool, asc_sign: int) -> Placement:
    longitude = _norm360(longitude)
    si = _sign_index(longitude)
    ni = _nakshatra_index(longitude)
    house = ((si - asc_sign) % 12) + 1
    return Placement(
        name=name,
        longitude=round(longitude, 6),
        sign_index=si,
        sign=C.SIGNS[si],
        sign_en=C.SIGNS_EN[si],
        degrees_in_sign=round(longitude - si * 30.0, 6),
        nakshatra_index=ni,
        nakshatra=C.NAKSHATRAS[ni],
        pada=_pada(longitude),
        nakshatra_lord=C.NAKSHATRA_LORDS[ni % 9],
        retrograde=retro,
        house=house,
    )


def _calc_body(jd: float, body: int) -> tuple[float, float, str]:
    """Return (longitude, speed, ephemeris_used) for a body, with fallback."""
    try:
        vals, retflag = swe.calc_ut(jd, body, _FLAGS_SWIEPH)
        if retflag < 0:
            raise swe.Error("swieph returned error flag")
        return vals[0], vals[3], "swieph"
    except swe.Error:
        vals, _ = swe.calc_ut(jd, body, _FLAGS_MOSEPH)
        return vals[0], vals[3], "moseph"


def compute_chart(b: BirthInput) -> Chart:
    """Cast a full Vedic natal chart from birth data."""
    swe.set_sid_mode(AYANAMSA)
    jd = to_julian_day_ut(b)

    ephemeris_used = "swieph"

    # Ascendant (lagna) — houses_ex in sidereal mode. ascmc[0] is the ascendant.
    cusps, ascmc = swe.houses_ex(jd, b.lat, b.lon, HOUSE_SYSTEM, swe.FLG_SIDEREAL)
    asc_long = _norm360(ascmc[0])
    asc_sign = _sign_index(asc_long)
    ascendant = _placement("Ascendant", asc_long, False, asc_sign)

    planets: list[Placement] = []
    for name, body in C.GRAHAS:
        longitude, speed, src = _calc_body(jd, body)
        if src == "moseph":
            ephemeris_used = "moseph"
        if name == "Rahu":
            # Mean node: Rahu is the node itself; retrograde by convention.
            rahu_long = longitude
            planets.append(_placement("Rahu", rahu_long, True, asc_sign))
            planets.append(_placement("Ketu", rahu_long + 180.0, True, asc_sign))
        else:
            planets.append(_placement(name, longitude, speed < 0, asc_sign))

    return Chart(
        input=_input_dict(b),
        julian_day_ut=round(jd, 8),
        ayanamsa=round(swe.get_ayanamsa_ut(jd), 6),
        ephemeris=ephemeris_used,
        ascendant=ascendant,
        planets=planets,
    )


def _input_dict(b: BirthInput) -> dict:
    return {
        "name": b.name,
        "date": f"{b.year:04d}-{b.month:02d}-{b.day:02d}",
        "time": f"{b.hour:02d}:{b.minute:02d}:{b.second:02d}",
        "tz": b.tz,
        "lat": b.lat,
        "lon": b.lon,
    }


def chart_to_dict(chart: Chart) -> dict:
    d = asdict(chart)
    return d
