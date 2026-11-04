"""Export Panchang golden vectors from an independent Python implementation.

Ground truth for the on-device Kotlin Panchang (astrocore Panchang.kt): for
each (date, city) the Kotlin engine must reproduce the term indices exactly and
every time within the test tolerance.

Conventions (Drik-style):
  - Ayanamsa  : Lahiri, sidereal, Moshier ephemeris (no data files)
  - Day       : sunrise to next sunrise at the place
  - Rise/set  : Sun by its upper limb with standard refraction; Moon by its
                disc centre without refraction (as Drik Panchang); sea level
  - Terms     : tithi = (Moon - Sun) / 12, nakshatra = Moon / 13°20',
                yoga = (Sun + Moon) / 13°20', karana = (Moon - Sun) / 6
  - Spans     : every term that touches [sunrise, next sunrise), with its true
                start and end (end times by bisection to 1 second)
  - Timings   : Rahu kaal / Yamaganda / Gulika = one eighth of daylight;
                Abhijit = 8th of 15 day muhurtas (none on Wednesday);
                Brahma muhurta = 14th of 15 night muhurtas
  - Observances by the tithi at each vrat's kaal: Ekadashi at arunodaya
    (sunrise - 96 min), Purnima/Amavasya at sunrise, Pradosh at sunset + 96
    min, Sankashti Chaturthi at moonrise, Masik Shivaratri at mid-night; a
    tithi at two kaals counts on the first day, one between two kaals on the
    civil day of its midpoint; Sankranti on the civil day of the Sun's
    sidereal sign ingress

Run:
    .venv/bin/python export_panchang_golden.py
Writes:
    engine/golden/panchang.json
    astrocore/src/test/resources/golden/panchang.json
"""

import json
from datetime import date, datetime, time, timedelta, timezone
from pathlib import Path
from zoneinfo import ZoneInfo

import swisseph as swe

swe.set_sid_mode(swe.SIDM_LAHIRI)
FLAGS = swe.FLG_SIDEREAL | swe.FLG_MOSEPH
ONE_SECOND = 1.0 / 86400.0
NAK_ARC = 360.0 / 27.0

CITIES = {
    "Delhi": (28.6139, 77.2090),
    "Chennai": (13.0827, 80.2707),
    "Mumbai": (19.0760, 72.8777),
    "Kolkata": (22.5726, 88.3639),
}
TZ = "Asia/Kolkata"

DATES = [
    date(2024, 4, 8),    # new moon (total solar eclipse), Somvati Amavasya
    date(2024, 11, 1),   # Diwali Amavasya, Friday
    date(2025, 1, 14),   # Makara Sankranti
    date(2025, 1, 15),   # Wednesday: no Abhijit
    date(2025, 9, 7),    # full moon (total lunar eclipse)
    date(2026, 6, 21),   # longest day
    date(2026, 11, 3),
]

# Part of daylight (1..8) by weekday, 0 = Sunday.
RAHU = [8, 2, 7, 5, 6, 4, 3]
YAMAGANDA = [5, 4, 3, 2, 1, 7, 6]
GULIKA = [7, 6, 5, 4, 3, 2, 1]

TWO_MUHURTAS = 96.0 / 1440.0
VRATS = [
    ("EKADASHI", {10, 25}, lambda t: t["sunrise"] - TWO_MUHURTAS),
    ("PURNIMA", {14}, lambda t: t["sunrise"]),
    ("AMAVASYA", {29}, lambda t: t["sunrise"]),
    ("PRADOSH", {12, 27}, lambda t: t["sunset"] + TWO_MUHURTAS),
    ("SANKASHTI_CHATURTHI", {18}, lambda t: t["moonrise"]),
    ("MASIK_SHIVARATRI", {28}, lambda t: (t["sunset"] + t["next_sunrise"]) / 2),
]
OBSERVANCE_ORDER = [
    "EKADASHI", "PURNIMA", "AMAVASYA", "PRADOSH",
    "SANKASHTI_CHATURTHI", "MASIK_SHIVARATRI", "SANKRANTI",
]


def lon(jd: float, body: int) -> float:
    return swe.calc_ut(jd, body, FLAGS)[0][0]


def elongation(jd: float) -> float:
    return (lon(jd, swe.MOON) - lon(jd, swe.SUN)) % 360.0


def yoga_sum(jd: float) -> float:
    return (lon(jd, swe.MOON) + lon(jd, swe.SUN)) % 360.0


def moon(jd: float) -> float:
    return lon(jd, swe.MOON)


TERMS = {
    # name: (angle function, arc, count)
    "tithis": (elongation, 12.0, 30),
    "nakshatras": (moon, NAK_ARC, 27),
    "yogas": (yoga_sum, NAK_ARC, 27),
    "karanas": (elongation, 6.0, 60),
}


def signed(angle: float, boundary: float) -> float:
    return ((angle - boundary + 180.0) % 360.0) - 180.0


def bisect(fn, boundary: float, lo: float, hi: float) -> float:
    while hi - lo > ONE_SECOND:
        mid = (lo + hi) / 2.0
        if signed(fn(mid), boundary) >= 0:
            hi = mid
        else:
            lo = mid
    return hi


def crossing_after(fn, boundary: float, t0: float) -> float:
    lo = t0
    hi = t0 + 0.25
    while signed(fn(hi), boundary) < 0:
        lo, hi = hi, hi + 0.25
    return bisect(fn, boundary, lo, hi)


def crossing_before(fn, boundary: float, t0: float) -> float:
    hi = t0
    lo = t0 - 0.25
    while signed(fn(lo), boundary) >= 0:
        lo, hi = lo - 0.25, lo
    return bisect(fn, boundary, lo, hi)


def spans(name: str, sunrise: float, next_sunrise: float) -> list:
    fn, arc, count = TERMS[name]
    index = int(fn(sunrise) // arc) % count
    start = crossing_before(fn, index * arc, sunrise)
    out = []
    while True:
        end = crossing_after(fn, ((index + 1) % count) * arc, max(start, sunrise))
        out.append((index, start, end))
        if end >= next_sunrise:
            return out
        index = (index + 1) % count
        start = end


MOON_RISE_BITS = swe.BIT_DISC_CENTER | swe.BIT_NO_REFRACTION


def rise_set(jd_from: float, body: int, lat: float, lon_: float, rsmi: int):
    if body == swe.MOON:
        rsmi |= MOON_RISE_BITS
    res, tret = swe.rise_trans(jd_from, body, rsmi, (lon_, lat, 0.0), 0.0, 0.0, swe.FLG_MOSEPH)
    if res != 0 or tret[0] - jd_from > 1.0:
        return None
    return tret[0]


def jd_of(dt: datetime) -> float:
    u = dt.astimezone(timezone.utc)
    hours = u.hour + u.minute / 60.0 + (u.second + u.microsecond / 1e6) / 3600.0
    return swe.julday(u.year, u.month, u.day, hours, swe.GREG_CAL)


def local_midnight(d: date) -> float:
    return jd_of(datetime.combine(d, time(0, 0), ZoneInfo(TZ)))


def iso(jd: float) -> str:
    millis = round((jd - 2440587.5) * 86400000.0)
    return datetime.fromtimestamp(millis / 1000.0, tz=timezone.utc).strftime("%Y-%m-%dT%H:%M:%S.%f")[:-3] + "Z"


def sun_times(d: date, lat: float, lon_: float):
    rise_flag = swe.CALC_RISE
    set_flag = swe.CALC_SET
    sunrise = rise_set(local_midnight(d), swe.SUN, lat, lon_, rise_flag)
    sunset = rise_set(sunrise, swe.SUN, lat, lon_, set_flag)
    next_sunrise = rise_set(sunset, swe.SUN, lat, lon_, rise_flag)
    prev_sunset = rise_set(sunrise - 1.0, swe.SUN, lat, lon_, set_flag)
    return sunrise, sunset, next_sunrise, prev_sunset


def window(start: float, end: float) -> dict:
    return {"start": iso(start), "end": iso(end)}


def eighth(sunrise: float, sunset: float, part: int) -> dict:
    p = (sunset - sunrise) / 8.0
    return window(sunrise + (part - 1) * p, sunrise + part * p)


def within(event, start: float, end: float):
    return event if event is not None and start <= event < end else None


def panchang(d: date, lat: float, lon_: float) -> dict:
    sunrise, sunset, next_sunrise, prev_sunset = sun_times(d, lat, lon_)
    vara = (d.weekday() + 1) % 7
    day = sunset - sunrise
    night = sunrise - prev_sunset
    moonrise = within(rise_set(sunrise, swe.MOON, lat, lon_, swe.CALC_RISE), sunrise, next_sunrise)
    moonset = within(rise_set(sunrise, swe.MOON, lat, lon_, swe.CALC_SET), sunrise, next_sunrise)
    out = {
        "sunrise": iso(sunrise),
        "sunset": iso(sunset),
        "next_sunrise": iso(next_sunrise),
        "moonrise": iso(moonrise) if moonrise is not None else None,
        "moonset": iso(moonset) if moonset is not None else None,
        "vara": vara,
    }
    for name in TERMS:
        out[name] = [
            {"index": i, "start": iso(s), "end": iso(e)}
            for i, s, e in spans(name, sunrise, next_sunrise)
        ]
    out["rahu_kaal"] = eighth(sunrise, sunset, RAHU[vara])
    out["yamaganda"] = eighth(sunrise, sunset, YAMAGANDA[vara])
    out["gulika"] = eighth(sunrise, sunset, GULIKA[vara])
    out["abhijit"] = None if vara == 3 else window(sunrise + 7 * day / 15, sunrise + 8 * day / 15)
    out["brahma_muhurta"] = window(sunrise - 2 * night / 15, sunrise - night / 15)
    return out


def civil_date(jd: float) -> date:
    millis = round((jd - 2440587.5) * 86400000.0)
    return datetime.fromtimestamp(millis / 1000.0, tz=timezone.utc).astimezone(ZoneInfo(TZ)).date()


def day_times(start: date, days: int, lat: float, lon_: float) -> dict:
    sunrises = {
        start + timedelta(days=k): rise_set(local_midnight(start + timedelta(days=k)), swe.SUN, lat, lon_, swe.CALC_RISE)
        for k in range(-1, days + 2)
    }
    out = {}
    for k in range(-1, days + 1):
        d = start + timedelta(days=k)
        sunset = rise_set(sunrises[d], swe.SUN, lat, lon_, swe.CALC_SET)
        _, tret = swe.rise_trans(sunset - 0.25, swe.MOON, swe.CALC_RISE | MOON_RISE_BITS,
                                 (lon_, lat, 0.0), 0.0, 0.0, swe.FLG_MOSEPH)
        out[d] = {"sunrise": sunrises[d], "sunset": sunset,
                  "next_sunrise": sunrises[d + timedelta(days=1)], "moonrise": tret[0]}
    return out


def observances(start: date, days: int, lat: float, lon_: float) -> list:
    times = day_times(start, days, lat, lon_)
    end = start + timedelta(days=days)
    found = []
    for kind, tithis, kaal in VRATS:
        at = {d: int(elongation(kaal(t)) // 12.0) for d, t in times.items()}
        for k in range(days):
            d = start + timedelta(days=k)
            t = at[d]
            if t in tithis and t != at[d - timedelta(days=1)]:
                found.append((d, kind, t, None))
            skipped = (t + 1) % 30
            if skipped in tithis and (at[d + timedelta(days=1)] - t) % 30 == 2:
                begins = crossing_after(elongation, skipped * 12.0, kaal(times[d]))
                ends = crossing_after(elongation, ((skipped + 1) % 30) * 12.0, begins)
                day = civil_date((begins + ends) / 2.0)
                if day < end:
                    found.append((day, kind, skipped, None))
    for k in range(days):
        d = start + timedelta(days=k)
        sign_today = int(lon(local_midnight(d), swe.SUN) // 30.0)
        sign_next = int(lon(local_midnight(d + timedelta(days=1)), swe.SUN) // 30.0)
        if sign_today != sign_next:
            found.append((d, "SANKRANTI", None, sign_next))
    found.sort(key=lambda f: (f[0], OBSERVANCE_ORDER.index(f[1])))
    return [{"date": d.isoformat(), "kind": kind, "tithi": t, "sign": sign} for d, kind, t, sign in found]


def main() -> None:
    cases = []
    for d in DATES:
        for city, (lat, lon_) in CITIES.items():
            case = {"label": f"{city} {d.isoformat()}", "date": d.isoformat(),
                    "lat": lat, "lon": lon_, "tz": TZ}
            case.update(panchang(d, lat, lon_))
            cases.append(case)

    observance_cases = []
    for city, start, days in [("Delhi", date(2024, 10, 20), 30), ("Chennai", date(2025, 1, 1), 30)]:
        lat, lon_ = CITIES[city]
        observance_cases.append({
            "label": f"{city} from {start.isoformat()}", "from": start.isoformat(), "days": days,
            "lat": lat, "lon": lon_, "tz": TZ,
            "observances": observances(start, days, lat, lon_),
        })

    payload = json.dumps({"days": cases, "observances": observance_cases}, indent=2)
    engine_golden = Path(__file__).parent / "golden"
    kotlin_golden = Path(__file__).parent.parent / "astrocore" / "src" / "test" / "resources" / "golden"
    engine_golden.mkdir(exist_ok=True)
    kotlin_golden.mkdir(parents=True, exist_ok=True)
    (engine_golden / "panchang.json").write_text(payload + "\n")
    (kotlin_golden / "panchang.json").write_text(payload + "\n")
    print(f"Wrote {len(cases)} day vectors and {len(observance_cases)} observance runs -> panchang.json")


if __name__ == "__main__":
    main()
