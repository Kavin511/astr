"""Export golden vectors for the Kotlin timing engine (Timing.kt, Muhurta.kt).

An independent implementation on pyswisseph (Moshier, Lahiri, sidereal), written
from the same classical rules. Output: engine/golden/timing.json, copied to
astrocore/src/test/resources/golden/timing.json.

Run: .venv/bin/python export_timing_golden.py
"""
import datetime as dt
import json
import math
import os
from zoneinfo import ZoneInfo

import swisseph as swe

swe.set_sid_mode(swe.SIDM_LAHIRI)
FLAGS = swe.FLG_MOSEPH | swe.FLG_SIDEREAL | swe.FLG_SPEED
UTC = dt.timezone.utc
STEP = 0.25
MINUTE = 1 / 1440

RANGE = (dt.datetime(2026, 12, 1, tzinfo=UTC), dt.datetime(2032, 1, 1, tzinfo=UTC))
DAYS_FROM, DAYS = dt.date(2027, 1, 1), 365

BODIES = {"SUN": swe.SUN, "MOON": swe.MOON, "MARS": swe.MARS, "MERCURY": swe.MERCURY,
          "JUPITER": swe.JUPITER, "VENUS": swe.VENUS, "SATURN": swe.SATURN, "RAHU_MEAN": swe.MEAN_NODE}
NAMES = {"SUN": "Sun", "MOON": "Moon", "MARS": "Mars", "MERCURY": "Mercury", "JUPITER": "Jupiter",
         "VENUS": "Venus", "SATURN": "Saturn", "RAHU_MEAN": "Rahu"}
SIGN_LORD = ["Mars", "Venus", "Mercury", "Moon", "Sun", "Mercury", "Venus", "Mars", "Jupiter", "Saturn", "Saturn", "Jupiter"]
COMBUST = {"JUPITER": (11, 11), "VENUS": (10, 8), "MERCURY": (14, 12)}
ARC = 360 / 27

CHARTS = [
    dict(label="delhi-1985", y=1985, mo=3, d=14, h=6, mi=20, tz="Asia/Kolkata", lat=28.6139, lon=77.2090),
    dict(label="chennai-1992", y=1992, mo=8, d=2, h=23, mi=45, tz="Asia/Kolkata", lat=13.0827, lon=80.2707),
    dict(label="mumbai-1998", y=1998, mo=12, d=25, h=11, mi=5, tz="Asia/Kolkata", lat=19.0760, lon=72.8777),
    dict(label="kolkata-2003", y=2003, mo=5, d=9, h=17, mi=30, tz="Asia/Kolkata", lat=22.5726, lon=88.3639),
    dict(label="bengaluru-1979", y=1979, mo=10, d=18, h=2, mi=10, tz="Asia/Kolkata", lat=12.9716, lon=77.5946),
    dict(label="coimbatore-1995", y=1995, mo=1, d=30, h=14, mi=55, tz="Asia/Kolkata", lat=11.0168, lon=76.9558),
    dict(label="pune-2024", y=2024, mo=2, d=25, h=8, mi=0, tz="Asia/Kolkata", lat=18.5204, lon=73.8567),
]
PLACES = [dict(label="madurai", lat=9.9252, lon=78.1198, tz="Asia/Kolkata"),
          dict(label="delhi", lat=28.6139, lon=77.2090, tz="Asia/Kolkata")]

norm = lambda x: x % 360
sign = lambda lon: int(norm(lon) // 30)
pos = lambda jd, b: swe.calc_ut(jd, BODIES[b], FLAGS)[0]
jd_of = lambda t: swe.julday(t.year, t.month, t.day, t.hour + t.minute / 60 + t.second / 3600)


def iso(jd):
    y, m, d, h = swe.revjul(jd)
    t = dt.datetime(y, m, d, tzinfo=UTC) + dt.timedelta(hours=h)
    return t.isoformat().replace("+00:00", "Z")


def changes(lo, hi, f):
    out, t, v = [], lo, f(lo)
    while t < hi:
        n = min(t + STEP, hi)
        nv = f(n)
        if nv != v:
            a, b = t, n
            while b - a > MINUTE / 4:
                m = (a + b) / 2
                if f(m) == v:
                    a = m
                else:
                    b = m
            out.append((b, v, f(b)))
        t, v = n, nv
    return out


def windows(lo, hi, f):
    out, start = [], (lo if f(lo) else None)
    for t, _, on in changes(lo, hi, f):
        if on:
            start = t
        elif start is not None:
            out.append([iso(start), iso(t)])
            start = None
    if start is not None:
        out.append([iso(start), iso(hi)])
    return out


def sep(a, b):
    return abs((a - b + 180) % 360 - 180)


def combust(jd, b):
    p = pos(jd, b)
    d, r = COMBUST[b]
    return sep(p[0], pos(jd, "SUN")[0]) < (r if p[3] < 0 else d)


def house(frm, to):
    return (to - frm) % 12 + 1


def backdrop(j, s, r, moon):
    j, s, r = house(moon, j), house(moon, s), house(moon, r)
    return ((2 if j in (2, 5, 7, 9, 11) else -1 if j in (8, 12) else 0)
            + (2 if s in (3, 6, 11) else -2 if s in (4, 8, 12, 1, 2) else -1 if s == 5 else 0)
            + (1 if r in (3, 6, 11) else -1 if r == 1 else 0))


def natal(c):
    local = dt.datetime(c["y"], c["mo"], c["d"], c["h"], c["mi"], tzinfo=ZoneInfo(c["tz"])).astimezone(UTC)
    jd = jd_of(local)
    asc = swe.houses_ex(jd, c["lat"], c["lon"], b"W", swe.FLG_SIDEREAL)[1][0]
    planets = {NAMES[b]: norm(pos(jd, b)[0]) for b in BODIES}
    return jd, sign(asc), planets


def double_transit(spans, lagna, planets, h):
    hs = (lagna + h - 1) % 12
    ls = sign(planets[SIGN_LORD[hs]])
    reach = lambda p, rs: house(p, hs) in rs or house(p, ls) in rs
    on = [reach(sp["j"], (1, 5, 7, 9)) and reach(sp["s"], (1, 3, 7, 10)) for sp in spans]
    out = []
    for sp, ok in zip(spans, on):
        if not ok:
            continue
        if out and out[-1][1] == sp["start"]:
            out[-1][1] = sp["end"]
        else:
            out.append([sp["start"], sp["end"]])
    return out


def dasha(moon_lon, birth_jd, lo, hi):
    seq = ["Ketu", "Venus", "Sun", "Moon", "Mars", "Rahu", "Jupiter", "Saturn", "Mercury"]
    yrs = dict(Ketu=7, Venus=20, Sun=6, Moon=10, Mars=7, Rahu=18, Jupiter=16, Saturn=19, Mercury=17)
    nak = int(moon_lon // ARC)
    first = seq[nak % 9]
    frac = (moon_lon % ARC) / ARC
    out = []

    def walk(lord, start, length, lords, level):
        end = start + length * 365.25
        if end <= birth_jd or end <= lo or start >= hi:
            return
        out.append(dict(level=level, lords=lords, start=iso(max(start, birth_jd)), end=iso(end)))
        if level < 3:
            i, t = seq.index(lord), start
            for k in range(9):
                sub = seq[(i + k) % 9]
                sl = length * yrs[sub] / 120
                walk(sub, t, sl, lords + [sub], level + 1)
                t += sl * 365.25

    i = seq.index(first)
    for k in range(9):
        lord = seq[(i + k) % 9]
        if k == 0:
            walk(lord, birth_jd - frac * yrs[lord] * 365.25, yrs[lord], [lord], 1)
            t = birth_jd + yrs[lord] * (1 - frac) * 365.25
        else:
            walk(lord, t, yrs[lord], [lord], 1)
            t += yrs[lord] * 365.25
    return out


RULES = {
    "CAREER": ({0, 7, 12, 3, 11, 20, 25, 4, 13, 16, 26, 21, 22, 6, 14}, {0: 1, 1: 1, 3: 2, 4: 2, 5: 1}),
    "MARRIAGE": ({3, 4, 9, 11, 12, 14, 16, 18, 20, 25, 26}, {1: 1, 3: 2, 4: 2, 5: 2, 0: 1}),
    "PROPERTY": ({3, 4, 7, 11, 20, 25, 12, 13, 14, 16, 21, 22, 23, 26}, {1: 1, 3: 1, 4: 2, 5: 2}),
    "VEHICLE": ({0, 4, 6, 7, 12, 13, 14, 16, 21, 22, 23, 26}, {1: 1, 3: 1, 4: 1, 5: 2}),
    "FINANCE": ({0, 7, 12, 6, 14, 21, 22, 23, 3, 4, 13, 16, 26, 11, 20, 25}, {3: 2, 4: 2, 5: 1}),
    "GENERAL": (set(), {}),
}
TARA = [-1, 2, -2, 2, -2, 2, -4, 2, 2]
CHANDRA = [0, 1, 0, 2, -1, 0, 2, 2, -5, 0, 2, 2, -2]


def karana_type(k):
    return {0: 10, 57: 7, 58: 8, 59: 9}.get(k, (k - 1) % 7)


def day(date, place, moon_sign, birth_nak):
    midnight = dt.datetime(date.year, date.month, date.day, tzinfo=ZoneInfo(place["tz"])).astimezone(UTC)
    geo = (place["lon"], place["lat"], 0)
    rise = swe.rise_trans(jd_of(midnight), swe.SUN, swe.CALC_RISE, geo, 0, 0, swe.FLG_MOSEPH)[1][0]
    sset = swe.rise_trans(rise, swe.SUN, swe.CALC_SET, geo, 0, 0, swe.FLG_MOSEPH)[1][0]
    sun, moon = norm(pos(rise, "SUN")[0]), norm(pos(rise, "MOON")[0])
    el = norm(moon - sun)
    vara = (date.weekday() + 1) % 7
    f = dict(tithi=int(el // 12) % 30, nakshatra=int(moon // ARC) % 27, yoga=int(norm(moon + sun) // ARC) % 27,
             karana_type=karana_type(int(el // 6) % 60), moon_sign=sign(moon), sun_sign=sign(sun),
             jupiter_sign=sign(pos(rise, "JUPITER")[0]), saturn_sign=sign(pos(rise, "SATURN")[0]),
             rahu_sign=sign(pos(rise, "RAHU_MEAN")[0]),
             mercury_retro=pos(rise, "MERCURY")[3] < 0, mars_retro=pos(rise, "MARS")[3] < 0,
             jupiter_combust=combust(rise, "JUPITER"), venus_combust=combust(rise, "VENUS"))
    tara = (f["nakshatra"] - birth_nak) % 27 % 9
    ch = house(moon_sign, f["moon_sign"])
    t = f["tithi"]
    base = TARA[tara] + CHANDRA[ch]
    rikta = t % 15 in (3, 8, 13)
    base += (-3 if rikta else 0) + (-4 if t == 29 else 0) + (1 if t == 14 else 0) + (-1 if 25 <= t <= 28 else 0) + (1 if t < 15 else 0)
    base += (-2 if f["yoga"] in (0, 5, 8, 9, 12, 14, 16, 18, 26) else 0) + (-2 if f["karana_type"] == 6 else 0)
    base += (-2 if f["nakshatra"] in (1, 2, 5, 8, 9, 10, 15, 17, 19, 24) else 0) + (-1 if vara in (2, 6) else 0)
    blocked = ch == 8 or tara == 6 or t == 29 or rikta
    bd = backdrop(f["jupiter_sign"], f["saturn_sign"], f["rahu_sign"], moon_sign)
    tamil_bad = f["sun_sign"] in (3, 5, 8)
    scores = {}
    for p, (naks, wd) in RULES.items():
        if blocked:
            scores[p] = None
            continue
        s = base + bd + (3 if f["nakshatra"] in naks else 0) + wd.get(vara, 0)
        if p == "MARRIAGE":
            s -= (6 if f["jupiter_combust"] or f["venus_combust"] else 0) + (6 if tamil_bad else 0)
        elif p == "PROPERTY":
            s -= (4 if tamil_bad else 0) + (3 if f["mars_retro"] else 0)
        elif p == "VEHICLE":
            s -= (6 if f["venus_combust"] else 0) + (3 if f["mars_retro"] else 0) + (1 if f["mercury_retro"] else 0)
        elif p in ("CAREER", "FINANCE"):
            s -= 1 if f["mercury_retro"] else 0
        scores[p] = s
    return dict(date=date.isoformat(), sunrise=iso(rise), sunset=iso(sset), vara=vara, **f, tara=tara,
                chandra_bala=ch, base=base, backdrop=bd, blocked=blocked, scores=scores)


def main():
    lo, hi = jd_of(RANGE[0]), jd_of(RANGE[1])
    out = dict(range=[iso(lo), iso(hi)], ingresses=[], stations=[], retrograde={}, combust={})
    for b in ("JUPITER", "SATURN", "RAHU_MEAN"):
        for t, a, c in changes(lo, hi, lambda x: sign(pos(x, b)[0])):
            out["ingresses"].append(dict(body=b, at=iso(t), from_sign=a, to_sign=c, retrograde=pos(t, b)[3] < 0))
    for b in ("JUPITER", "SATURN", "MERCURY", "VENUS", "MARS"):
        for t, _, r in changes(lo, hi, lambda x: pos(x, b)[3] < 0):
            out["stations"].append(dict(body=b, at=iso(t), kind="RETROGRADE" if r else "DIRECT", sign=sign(pos(t, b)[0])))
        out["retrograde"][b] = windows(lo, hi, lambda x: pos(x, b)[3] < 0)
    for b in COMBUST:
        out["combust"][b] = windows(lo, hi, lambda x: combust(x, b))

    place = PLACES[0]
    geo = (place["lon"], place["lat"], 0)
    out["eclipse_place"] = place
    out["eclipses"] = []
    for kind, glob, loc in (("SOLAR", swe.sol_eclipse_when_glob, swe.sol_eclipse_when_loc),
                            ("LUNAR", swe.lun_eclipse_when, swe.lun_eclipse_when_loc)):
        t = lo
        while True:
            rc, tret = glob(t, swe.FLG_MOSEPH, 0)
            if tret[0] >= hi:
                break
            _, local, _ = loc(tret[0] - 1, geo, swe.FLG_MOSEPH)
            typ = ("TOTAL" if rc & swe.ECL_TOTAL else "HYBRID" if rc & swe.ECL_ANNULAR_TOTAL else
                   "ANNULAR" if rc & swe.ECL_ANNULAR else "PARTIAL" if rc & swe.ECL_PARTIAL else "PENUMBRAL")
            out["eclipses"].append(dict(kind=kind, max=iso(tret[0]), type=typ, visible=abs(local[0] - tret[0]) < 1))
            t = tret[0] + 20
    out["eclipses"].sort(key=lambda e: e["max"])

    events = sorted((t, b, c) for b in ("JUPITER", "SATURN", "RAHU_MEAN") for t, _, c in
                    changes(lo, hi, lambda x: sign(pos(x, b)[0])))
    cur = {b: sign(pos(lo, b)[0]) for b in ("JUPITER", "SATURN", "RAHU_MEAN")}
    spans, start = [], lo
    for t, b, c in events:
        if t > start:
            spans.append(dict(start=iso(start), end=iso(t), j=cur["JUPITER"], s=cur["SATURN"], r=cur["RAHU_MEAN"]))
        cur[b], start = c, t
    spans.append(dict(start=iso(start), end=iso(hi), j=cur["JUPITER"], s=cur["SATURN"], r=cur["RAHU_MEAN"]))
    out["sky_spans"] = spans

    out["charts"] = []
    for i, c in enumerate(CHARTS):
        bjd, lagna, planets = natal(c)
        moon_sign, birth_nak = sign(planets["Moon"]), int(planets["Moon"] // ARC)
        crossings = {}
        for b, target in (("SATURN", "Saturn"), ("SATURN", "Jupiter"), ("JUPITER", "Moon")):
            f = lambda x: ((pos(x, b)[0] - planets[target] + 180) % 360 - 180) >= 0
            diff = lambda x: abs((pos(x, b)[0] - planets[target] + 180) % 360 - 180)
            crossings[f"{b}>{target}"] = [iso(t) for t, _, _ in changes(lo, hi, f) if diff(t) < 1]
        place = PLACES[i % len(PLACES)]
        out["charts"].append(dict(
            label=c["label"], birth={k: c[k] for k in ("y", "mo", "d", "h", "mi", "tz", "lat", "lon")},
            lagna_sign=lagna, moon_sign=moon_sign, birth_nakshatra=birth_nak,
            planet_signs={n: sign(v) for n, v in planets.items()},
            backdrop=[backdrop(sp["j"], sp["s"], sp["r"], moon_sign) for sp in spans],
            double_transit={str(h): double_transit(spans, lagna, planets, h) for h in (4, 7, 10, 11)},
            crossings=crossings,
            dasha=dasha(planets["Moon"], bjd, lo, hi),
            place=place,
            days=[day(DAYS_FROM + dt.timedelta(days=k), place, moon_sign, birth_nak) for k in range(DAYS)] if i < 3 else [],
        ))
    path = os.path.join(os.path.dirname(os.path.abspath(__file__)), "golden", "timing.json")
    with open(path, "w") as fh:
        json.dump(out, fh, separators=(",", ":"))
    print(path, len(out["ingresses"]), "ingresses", len(out["stations"]), "stations",
          sum(len(c["days"]) for c in out["charts"]), "days")


if __name__ == "__main__":
    main()
