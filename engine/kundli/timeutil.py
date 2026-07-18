"""Time & place handling — the #1 source of silent chart errors.

The birth chart is computed in Universal Time (UT). The user supplies *local*
wall-clock time at the birth place, so we must convert local -> UT using the
correct historical timezone rules for that date. A wrong offset shifts the
ascendant (lagna) and every time-sensitive value.

We use Python's zoneinfo (IANA tz database, includes historical DST) for the
conversion, then Swiss Ephemeris julday for the Julian Day in UT.
"""

from __future__ import annotations

from dataclasses import dataclass
from datetime import datetime
from zoneinfo import ZoneInfo

import swisseph as swe


@dataclass(frozen=True)
class BirthInput:
    """Everything needed to cast a chart.

    year/month/day/hour/minute/second are LOCAL wall-clock time at the place of
    birth. tz is an IANA timezone name (e.g. "Asia/Kolkata"). lat/lon are decimal
    degrees, north/east positive.
    """
    year: int
    month: int
    day: int
    hour: int
    minute: int
    second: int
    tz: str
    lat: float
    lon: float
    name: str = ""


def to_julian_day_ut(b: BirthInput) -> float:
    """Convert a local birth time to Julian Day in UT.

    Steps: build a timezone-aware local datetime -> convert to UTC (this is where
    historical DST is applied) -> feed the UTC calendar values to swe.julday.
    """
    local = datetime(
        b.year, b.month, b.day, b.hour, b.minute, b.second,
        tzinfo=ZoneInfo(b.tz),
    )
    utc = local.astimezone(ZoneInfo("UTC"))
    hour_decimal = utc.hour + utc.minute / 60.0 + utc.second / 3600.0
    return swe.julday(utc.year, utc.month, utc.day, hour_decimal, swe.GREG_CAL)
