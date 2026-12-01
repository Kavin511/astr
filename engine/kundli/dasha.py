"""Vimshottari Dasha — the 120-year planetary period timeline.

Vimshottari is the most widely used dasha system in Vedic astrology. The whole
cycle spans 120 years, divided among the 9 grahas in a fixed order with fixed
durations. Which lord's Maha Dasha is running at birth — and how much of it is
left — is determined entirely by the MOON's position within its nakshatra:

  - The nakshatra the Moon occupies has a ruling lord (NAKSHATRA_LORDS, cycling
    every 9). That lord's Maha Dasha is the one operating at birth.
  - The Moon's fractional progress through that nakshatra tells us how much of
    the first dasha has ALREADY elapsed; the remainder is the birth "balance".

Everything downstream (the full timeline, the current running dasha, the first
level of Antar Dashas) follows deterministically from those two facts, so this
module is pure arithmetic on the Moon's longitude + the birth date — no
ephemeris. That keeps it directly golden-testable against the Kotlin port.

Convention notes (audit against AstroSage):
  - Year length: 365.25 days (Julian year), the standard Vimshottari convention.
  - Dates are computed forward from the birth instant in UT.
"""

from __future__ import annotations

from dataclasses import asdict, dataclass
from datetime import datetime, timedelta, timezone

from . import constants as C

# --- Fixed Vimshottari config ----------------------------------------------
# Lord order for the cycle and each lord's Maha Dasha length in years. The order
# is the same sequence as NAKSHATRA_LORDS; total = 120 years.
DASHA_SEQUENCE = [
    "Ketu", "Venus", "Sun", "Moon", "Mars", "Rahu", "Jupiter", "Saturn",
    "Mercury",
]
DASHA_YEARS = {
    "Ketu": 7, "Venus": 20, "Sun": 6, "Moon": 10, "Mars": 7, "Rahu": 18,
    "Jupiter": 16, "Saturn": 19, "Mercury": 17,
}
TOTAL_YEARS = 120
DAYS_PER_YEAR = 365.25


@dataclass
class DashaPeriod:
    """A single period (Maha or Antar) on the timeline."""
    lord: str
    start_date: str       # ISO-8601 UTC, e.g. "1990-01-01T06:30:00+00:00"
    end_date: str
    years: float          # length of this period in years


@dataclass
class Dasha:
    """Full Vimshottari result for one birth."""
    moon_longitude: float
    birth_nakshatra_index: int
    birth_nakshatra: str
    starting_lord: str
    balance_years: float          # remaining years of the first Maha Dasha at birth
    fraction_elapsed: float       # how far through the birth nakshatra the Moon is
    maha_dashas: list             # list[DashaPeriod] covering the 120-year cycle
    current: dict | None          # current Maha Dasha (+ Antar Dashas) at "now"


def _jd_to_datetime(jd_ut: float) -> datetime:
    """Convert a Julian Day (UT) to an aware UTC datetime.

    swe.julday is the inverse of this; we avoid importing swisseph here (this
    module is ephemeris-free) and use the standard JD->Gregorian conversion.
    JD 2440587.5 == 1970-01-01T00:00:00Z (the Unix epoch).
    """
    unix_seconds = (jd_ut - 2440587.5) * 86400.0
    return datetime(1970, 1, 1, tzinfo=timezone.utc) + timedelta(seconds=unix_seconds)


def _add_years(dt: datetime, years: float) -> datetime:
    return dt + timedelta(days=years * DAYS_PER_YEAR)


def _sequence_from(lord: str) -> list:
    """Return the 9-lord order starting at `lord` and wrapping around."""
    start = DASHA_SEQUENCE.index(lord)
    return [DASHA_SEQUENCE[(start + i) % 9] for i in range(9)]


def _antar_dashas(maha_lord: str, maha_start: datetime, maha_years: float) -> list:
    """First-level sub-periods (Antar/Bhukti) within a Maha Dasha.

    Each Antar's length = maha_years * (antar_lord_years / 120). The sub-sequence
    starts with the Maha lord itself, then follows the cycle order.
    """
    periods: list[DashaPeriod] = []
    cursor = maha_start
    for antar_lord in _sequence_from(maha_lord):
        yrs = maha_years * DASHA_YEARS[antar_lord] / TOTAL_YEARS
        end = _add_years(cursor, yrs)
        periods.append(DashaPeriod(
            lord=antar_lord,
            start_date=cursor.isoformat(),
            end_date=end.isoformat(),
            years=round(yrs, 8),
        ))
        cursor = end
    return periods


def _maha_antars(period: DashaPeriod) -> list:
    """Antars of a maha. The birth maha (shorter than its lord's full years) is
    divided as the full maha that began before birth, then cut at birth."""
    start = datetime.fromisoformat(period.start_date)
    full = float(DASHA_YEARS[period.lord])
    if period.years >= full - 1e-9:
        return _antar_dashas(period.lord, start, period.years)
    out = []
    for a in _antar_dashas(period.lord, _add_years(start, period.years - full), full):
        end = datetime.fromisoformat(a.end_date)
        if end <= start:
            continue
        if datetime.fromisoformat(a.start_date) < start:
            a = DashaPeriod(lord=a.lord, start_date=start.isoformat(), end_date=a.end_date,
                            years=round((end - start).total_seconds() / 86400 / DAYS_PER_YEAR, 8))
        out.append(a)
    return out


def compute_dasha(chart, now: datetime | None = None) -> Dasha:
    """Compute the Vimshottari dasha timeline from a computed Chart.

    Reads the Moon placement (longitude + nakshatra) and the birth instant
    (chart.julian_day_ut). `now` selects the current running dasha; if omitted,
    no current period is computed (keeps output deterministic for golden export;
    callers that want "current" pass an explicit fixed date).
    """
    moon = next(p for p in chart.planets if p.name == "Moon")
    birth_dt = _jd_to_datetime(chart.julian_day_ut)
    return compute_dasha_from_moon(
        moon_longitude=moon.longitude,
        birth_dt=birth_dt,
        now=now,
    )


def compute_dasha_from_moon(
    moon_longitude: float,
    birth_dt: datetime,
    now: datetime | None = None,
) -> Dasha:
    """Pure core: Vimshottari dasha from the Moon's longitude + birth datetime.

    This is the exact contract the Kotlin port implements, so both sides can be
    golden-tested with no ephemeris.
    """
    nak_index = int(moon_longitude // C.NAKSHATRA_ARC)
    starting_lord = C.NAKSHATRA_LORDS[nak_index % 9]

    within = moon_longitude % C.NAKSHATRA_ARC
    fraction_elapsed = within / C.NAKSHATRA_ARC
    balance_years = DASHA_YEARS[starting_lord] * (1.0 - fraction_elapsed)

    # Build the Maha Dasha timeline. First entry = balance of the starting lord
    # from birth; the rest follow the sequence with full durations until the
    # full 120-year cycle from the notional start is covered.
    maha: list[DashaPeriod] = []
    cursor = birth_dt
    seq = _sequence_from(starting_lord)

    # First (partial) Maha Dasha.
    first_end = _add_years(cursor, balance_years)
    maha.append(DashaPeriod(
        lord=starting_lord,
        start_date=cursor.isoformat(),
        end_date=first_end.isoformat(),
        years=round(balance_years, 8),
    ))
    cursor = first_end

    # Remaining lords with full durations. Continue the cycle for one full
    # revolution after the first (partial) lord so that the timeline spans the
    # complete 120-year cycle measured from the notional start.
    for i in range(1, 9):
        lord = seq[i]
        yrs = float(DASHA_YEARS[lord])
        end = _add_years(cursor, yrs)
        maha.append(DashaPeriod(
            lord=lord,
            start_date=cursor.isoformat(),
            end_date=end.isoformat(),
            years=round(yrs, 8),
        ))
        cursor = end

    # Optionally identify the current Maha Dasha and its Antar Dashas.
    current: dict | None = None
    if now is not None:
        if now.tzinfo is None:
            now = now.replace(tzinfo=timezone.utc)
        for period in maha:
            start = datetime.fromisoformat(period.start_date)
            end = datetime.fromisoformat(period.end_date)
            if start <= now < end:
                current = {
                    "maha": asdict(period),
                    "antar_dashas": [
                        asdict(a) for a in _maha_antars(period)
                    ],
                }
                break

    return Dasha(
        moon_longitude=round(moon_longitude, 6),
        birth_nakshatra_index=nak_index,
        birth_nakshatra=C.NAKSHATRAS[nak_index],
        starting_lord=starting_lord,
        balance_years=round(balance_years, 8),
        fraction_elapsed=round(fraction_elapsed, 8),
        maha_dashas=maha,
        current=current,
    )


def dasha_to_dict(dasha: Dasha) -> dict:
    return asdict(dasha)
