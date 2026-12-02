"""Export rising-sign (lagna) change times for the Kotlin MuhurtaHours.lagnaChanges.

pyswisseph houses_ex in sidereal Lahiri, whole days in UTC, changes found by 10-minute
sampling and bisection to a second. Output: golden/lagna.json, copied to
astrocore/src/test/resources/golden/lagna.json.

Run: .venv/bin/python export_lagna_golden.py
"""
import json

import swisseph as swe

swe.set_sid_mode(swe.SIDM_LAHIRI)
PLACES = [dict(label="madurai", lat=9.9252, lon=78.1198), dict(label="delhi", lat=28.6139, lon=77.2090),
          dict(label="srinagar", lat=34.0837, lon=74.7973)]
DAYS = [(2027, 1, 20), (2027, 6, 21), (2028, 2, 3)]
STEP, SECOND = 10 / 1440, 1 / 86400


def sign(jd, p):
    return int(swe.houses_ex(jd, p["lat"], p["lon"], b"W", swe.FLG_SIDEREAL)[1][0] // 30) % 12


def changes(lo, hi, p):
    out, t, s = [], lo, sign(lo, p)
    while t < hi:
        n = min(t + STEP, hi)
        ns = sign(n, p)
        if ns != s:
            a, b = t, n
            while b - a > SECOND:
                m = (a + b) / 2
                a, b = (m, b) if sign(m, p) == s else (a, m)
            out.append({"jd": b, "sign": ns})
            s = ns
        t = n
    return out


rows = []
for p in PLACES:
    for y, m, d in DAYS:
        start = swe.julday(y, m, d, 0.0)
        rows.append({"place": p, "from": start, "to": start + 1, "changes": changes(start, start + 1, p)})
with open("golden/lagna.json", "w") as fh:
    json.dump(rows, fh, indent=1)
print(len(rows), sum(len(r["changes"]) for r in rows))
