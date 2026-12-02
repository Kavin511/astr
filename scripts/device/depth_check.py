"""Scripted check of the release 1.5 depth features on a debug build.

Usage: engine/.venv/bin/python scripts/device/depth_check.py <adb-serial>
Needs a rootable emulator. Onboards a made-up profile (Madurai) with the clock at 1 Dec 2026 10:00 IST and
reads back the birth details the app saved. Oracles are independent pyswisseph code in this file and in
engine/ (export_timing_golden natal/day, kundli.porutham); screen text is only read to compare.
Cases: good hours of a planner best day, the step-backs on the "why astrologers differ" card, the 10-porutham
card on Match, and the birth-time note on the chart before and after moving the birth time near a lagna edge.
Writes scripts/device/runs/<timestamp>-depth/results.md plus a screenshot per case.
"""
import datetime
import math
import os
import re
import sys
import time
from zoneinfo import ZoneInfo

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
sys.path.insert(0, os.path.join(HERE, "..", "..", "engine"))
import swisseph as swe  # noqa: E402
import export_timing_golden as ref  # noqa: E402
from kundli.porutham import PORUTHAM_NAMES, compute_porutham  # noqa: E402
from ask_check import enter_birth, hide_kb, onboard, slow  # noqa: E402
from good_for_check import saved_profile  # noqa: E402
from planner_check import open_planner, wait_loaded  # noqa: E402
from ui import PKG, Device  # noqa: E402

TODAY = datetime.date(2026, 12, 1)
IST = ZoneInfo("Asia/Kolkata")
SIGNS = ["Aries", "Taurus", "Gemini", "Cancer", "Leo", "Virgo", "Libra", "Scorpio", "Sagittarius", "Capricorn",
         "Aquarius", "Pisces"]
GRADES = {"MATCH": "Match", "PARTIAL": "Partly", "NO": "No"}
MIN = 1 / 1440
RAHU, YAMA, GULI = [8, 2, 7, 5, 6, 4, 3], [5, 4, 3, 2, 1, 7, 6], [7, 6, 5, 4, 3, 2, 1]
MARRIAGE_LAGNAS = {2, 5, 6}
TIME = re.compile(r"(\d{1,2}):(\d{2})\s*([ap]m)", re.I)


def birth(profile):
    return dict(y=profile["year"], mo=profile["month"], d=profile["day"], h=profile["hour"], mi=profile["minute"],
                tz=profile["tz"], lat=profile["lat"], lon=profile["lon"])


def asc_sign(jd, lat, lon):
    return int(swe.houses_ex(jd, lat, lon, b"W", swe.FLG_SIDEREAL)[1][0] // 30) % 12


def jd_from_iso(s):
    t = datetime.datetime.fromisoformat(s.replace("Z", "+00:00"))
    return ref.jd_of(t.astimezone(datetime.timezone.utc))


def local_minutes(jd):
    y, m, d, h = swe.revjul(jd)
    t = (datetime.datetime(y, m, d, tzinfo=datetime.timezone.utc) + datetime.timedelta(hours=h, seconds=30)).astimezone(IST)
    return t.hour * 60 + t.minute


def expected_hours(date, profile):
    """Good/best daylight slots for a marriage goal, as (start_min, end_min, best) in IST minutes of the day."""
    b = birth(profile)
    _, lagna, planets = ref.natal(b)
    moon_sign = ref.sign(planets["Moon"])
    place = dict(lat=b["lat"], lon=b["lon"], tz=b["tz"])
    r = ref.day(date, place, moon_sign, int(planets["Moon"] // ref.ARC))
    rise, sset = jd_from_iso(r["sunrise"]), jd_from_iso(r["sunset"])
    vara = (date.weekday() + 1) % 7
    eighth = (sset - rise) / 8
    part = lambda p: (rise + (p - 1) * eighth, rise + p * eighth)
    kaals = {"rahu": part(RAHU[vara]), "yama": part(YAMA[vara]), "guli": part(GULI[vara])}
    if vara != 3:
        kaals["abhijit"] = (rise + 7 * (sset - rise) / 15, rise + 8 * (sset - rise) / 15)
    lat, lon = b["lat"], b["lon"]
    cuts, t, s = {rise, sset}, rise, asc_sign(rise, lat, lon)
    while t < sset:
        n = min(t + 10 * MIN, sset)
        if asc_sign(n, lat, lon) != s:
            lo, hi = t, n
            while hi - lo > 1 / 86400:
                m = (lo + hi) / 2
                lo, hi = (m, hi) if asc_sign(m, lat, lon) == s else (lo, m)
            cuts.add(hi)
            s = asc_sign(n, lat, lon)
        t = n
    cuts |= {x for w in kaals.values() for x in w if rise <= x <= sset}
    cuts = sorted(cuts)
    ashtama = {(moon_sign + 7) % 12, (lagna + 7) % 12}
    out = []
    for a, z in zip(cuts, cuts[1:]):
        if z - a <= 30 / 86400:
            continue
        mid = (a + z) / 2
        sign = asc_sign(mid, lat, lon)
        inside = {k for k, (s0, e0) in kaals.items() if s0 <= mid < e0}
        if inside & {"rahu", "yama", "guli"} or sign in ashtama:
            continue
        suits, abhijit = sign in MARRIAGE_LAGNAS, "abhijit" in inside
        if suits or abhijit:
            best = suits and abhijit
            if out and out[-1][3] == a and out[-1][2] == best:
                out[-1] = (out[-1][0], local_minutes(z), best, z)
            else:
                out.append((local_minutes(a), local_minutes(z), best, z))
    return [o[:3] for o in out]


def screen_minutes(text):
    h, m, ap = TIME.match(text).groups()
    return (int(h) % 12 + (12 if ap.lower() == "pm" else 0)) * 60 + int(m)


def expected_step_backs():
    start = datetime.datetime(TODAY.year, TODAY.month, TODAY.day, tzinfo=IST).astimezone(datetime.timezone.utc)
    lo = ref.jd_of(start)
    hi = lo + 5 * 365
    out = []
    for body, name in (("SATURN", "Saturn"), ("JUPITER", "Jupiter")):
        ing = ref.changes(lo - 400, hi + 400, lambda jd, b=body: ref.sign(ref.pos(jd, b)[0]))
        for (t, _, to), (end, _, _) in zip(ing, ing[1:]):
            if ref.pos(t, body)[3] < 0 and t < hi and end > lo:
                out.append((name, SIGNS[to], ist_date(t), ist_date(end)))
    return sorted(out, key=lambda x: x[2])


def ist_date(jd):
    y, m, d, h = swe.revjul(jd)
    return (datetime.datetime(y, m, d, tzinfo=datetime.timezone.utc) + datetime.timedelta(hours=h)).astimezone(IST).date()


def expected_birth_lines(b):
    """Birth-time note lines for birth dict b, from an independent search on pyswisseph."""
    jd, lagna, planets = ref.natal(b)
    lines = []
    shifts = []
    for sgn, earlier in ((-1, True), (1, False)):
        m = next((k for k in range(1, 11) if asc_sign(jd + sgn * k * MIN, b["lat"], b["lon"]) != lagna), None)
        if m:
            shifts.append((m, earlier))
    if shifts:
        m, earlier = min(shifts, key=lambda x: x[0])
        lines.append(f"Your lagna is near a sign edge. A birth time {m} min {'earlier' if earlier else 'later'} "
                     "would change it, and every house with it.")
    lon, speed = ref.pos(jd, "MOON")[0] % 360, ref.pos(jd, "MOON")[3]
    into = lon % ref.ARC
    before, after = into / speed * 1440, (ref.ARC - into) / speed * 1440
    mins, earlier = (before, True) if before < after else (after, False)
    if mins <= 30:
        lines.append(f"The Moon is near a nakshatra edge. A birth time {max(1, math.ceil(mins))} min "
                     f"{'earlier' if earlier else 'later'} would change your birth star and your dasha periods.")
    return lines


def near_edge_time(b):
    """A 5-minute birth time on the same day 1-9 minutes after a lagna change, for the time picker dial."""
    day0 = ref.jd_of(datetime.datetime(b["y"], b["mo"], b["d"], 7, tzinfo=IST).astimezone(datetime.timezone.utc))
    t, s = day0, asc_sign(day0, b["lat"], b["lon"])
    while t < day0 + 0.5:
        n = t + MIN
        ns = asc_sign(n, b["lat"], b["lon"])
        if ns != s:
            y, m, d, h = swe.revjul(n)
            c = (datetime.datetime(y, m, d, tzinfo=datetime.timezone.utc) + datetime.timedelta(hours=h)).astimezone(IST)
            pick = (c + datetime.timedelta(minutes=1)).replace(second=0, microsecond=0)
            pick += datetime.timedelta(minutes=(-pick.minute) % 5)
            if (pick - c).total_seconds() <= 9 * 60 and pick.hour < 12 and pick.minute >= 10:
                return pick
            s = ns
        t = n
    raise AssertionError("no lagna edge on that morning")


def note_lines(d):
    d.adb("shell", "input", "swipe", "500", "600", "500", "1400", "300")
    time.sleep(1)
    texts = [n["text"] for n in d.nodes() if n["text"]]
    if "Check your birth time" not in texts:
        return []
    i = texts.index("Check your birth time")
    return [t for t in texts[i + 1:i + 3] if not t.startswith("If the recorded time")]


def pick_time(d, hour, minute, pm=False):
    d.tap("PM" if pm else "AM", wait=1)
    d.tap(f"{hour} o'clock", wait=1)
    d.tap(f"{minute} minutes", wait=1)
    d.tap("OK", wait=2)


def fill_partner(d, mmddyyyy, hour, minute):
    d.scroll_to("Select date")
    d.tap("Select date", wait=2)
    d.tap("Switch to text input mode", wait=1)
    d.adb("shell", "input", "text", mmddyyyy)
    time.sleep(1)
    d.tap("OK", wait=2)
    d.scroll_to("Select time")
    d.tap("Select time", wait=2)
    pick_time(d, hour, minute)
    d.scroll_to("Place of birth")
    fields = [n for n in d.nodes() if n["text"] == "Place of birth"]
    d.adb("shell", "input", "tap", *map(str, fields[-1]["center"]))
    time.sleep(1)
    slow(d, "Madurai")
    time.sleep(3)
    hide_kb(d)
    n = [x for x in d.nodes() if x["text"] == "Tamil Nadu"][0]
    d.adb("shell", "input", "tap", *map(str, n["center"]))
    time.sleep(2)


def main(serial):
    d = Device(serial)
    d.adb("root", check=False)
    time.sleep(2)
    run = os.path.join(HERE, "runs", datetime.datetime.now().strftime("%Y%m%d-%H%M%S") + "-depth")
    os.makedirs(run)
    results = []

    def case(name, fn):
        try:
            results.append((name, "PASS", fn() or ""))
        except Exception as e:  # noqa: BLE001 — every failure is a case result
            results.append((name, "FAIL", f"{type(e).__name__}: {e}"))
        d.screenshot(os.path.join(run, re.sub(r"\W+", "_", name)[:60] + ".png"))

    d.adb("shell", "settings", "put", "global", "auto_time", "0")
    d.adb("shell", "date", TODAY.strftime("%m%d1000%Y.00"))
    onboard(d)
    d.tap("Today", wait=3, last=True)
    enter_birth(d)
    profile = saved_profile(d)

    open_planner(d)
    d.tap("Add a goal", wait=2)
    d.tap("Get married", wait=1)
    d.tap("Add", wait=3, last=True)
    wait_loaded(d)

    def good_hours():
        for _ in range(12):
            d.swipe(up=False)
        day_node = None
        for _ in range(15):
            day_node = next((n for n in d.nodes() if re.fullmatch(r"\w{3}, \d{1,2} \w{3,4} \d{4}", n["text"])), None)
            if day_node:
                break
            d.adb("shell", "input", "swipe", "500", "1600", "500", "1100", "400")
            time.sleep(1)
        assert day_node, "no best day on screen"
        date = datetime.datetime.strptime(day_node["text"].replace("Sept", "Sep"), "%a, %d %b %Y").date()
        d.adb("shell", "input", "tap", *map(str, day_node["center"]))
        time.sleep(4)
        d.scroll_to("Good hours")
        texts = [n["text"] for n in d.nodes() if n["text"]]
        i = texts.index("Good hours")
        rows = []
        for t in texts[i + 1:]:
            m = re.fullmatch(r"(.+?) – (.+?) · (Best|Good)", t)
            if not m:
                break
            rows.append((screen_minutes(m.group(1)), screen_minutes(m.group(2)), m.group(3) == "Best"))
        want = expected_hours(date, profile)
        assert rows, f"no hours listed for {date}; expected {want}"
        assert len(rows) == len(want), f"{date}: screen {rows} vs reference {want}"
        for g, w in zip(rows, want):
            assert abs(g[0] - w[0]) <= 1 and abs(g[1] - w[1]) <= 1 and g[2] == w[2], f"{date}: {g} vs {w}"
        return f"{date}: {len(rows)} slots, {sum(r[2] for r in rows)} best, all within 1 min of the reference"
    case("A best day's good hours match the reference", good_hours)

    def step_backs():
        d.scroll_to("Why astrologers give different dates")
        d.tap("Why astrologers give different dates", wait=6)
        lines = d.collect_all()
        got = []
        for t in lines:
            m = re.fullmatch(r"(Saturn|Jupiter) ↩ (\w+): (\d{1,2} \w{3,4} \d{4}) – (\d{1,2} \w{3,4} \d{4})", t)
            if m:
                p = lambda s: datetime.datetime.strptime(s.replace("Sept", "Sep"), "%d %b %Y").date()
                got.append((m.group(1), m.group(2), p(m.group(3)), p(m.group(4))))
        got = list(dict.fromkeys(got))
        want = expected_step_backs()
        assert len(got) == len(want), f"screen {got} vs reference {want}"
        for g, w in zip(got, want):
            assert g[:2] == w[:2] and abs((g[2] - w[2]).days) <= 1 and abs((g[3] - w[3]).days) <= 1, f"{g} vs {w}"
        return "; ".join(f"{g[0]} {g[1]} {g[2]}–{g[3]}" for g in got)
    case("The step-backs on the differ card match the reference", step_backs)

    def porutham():
        d.back(wait=2)
        d.tap("Match", wait=3, last=True)
        fill_partner(d, "03141994", 6, 45)
        fill_partner(d, "11021996", 10, 30)
        d.scroll_to("Check Compatibility")
        d.tap("Check Compatibility", wait=4)
        d.scroll_to("Tamil porutham (10)")
        title = d.find("Tamil porutham (10)")
        d.adb("shell", "input", "swipe", "500", str(title["center"][1]), "500", "250", "800")
        time.sleep(2)
        texts = [n["text"] for n in d.nodes() if n["text"]]
        section = texts[texts.index("Tamil porutham (10)"):]
        groom = dict(y=1994, mo=3, d=14, h=6, mi=45, tz="Asia/Kolkata", lat=profile["lat"], lon=profile["lon"])
        bride = dict(y=1996, mo=11, d=2, h=10, mi=30, tz="Asia/Kolkata", lat=profile["lat"], lon=profile["lon"])
        gm, bm = ref.natal(groom)[2]["Moon"], ref.natal(bride)[2]["Moon"]
        r = compute_porutham(int(bm // ref.ARC), ref.sign(bm), int(gm // ref.ARC), ref.sign(gm))
        want = [GRADES[r.results[n]] for n in PORUTHAM_NAMES]
        names = ["Dina", "Gana", "Mahendra", "Stree Deergha", "Yoni", "Rasi", "Rasi Adhipati", "Vasya", "Rajju", "Vedha"]
        got = [section[section.index(n) + 1] for n in names]
        assert got == want, f"screen {got} vs reference {want}"
        count = f"{r.matches} of 10 match" + (f" · {r.partials} partly" if r.partials else "")
        assert count in section, f"{count!r} not on screen"
        verdict = "Rajju or Vedha doesn't match" if r.blocked else "Rajju and Vedha both match"
        assert any(t.startswith(verdict) for t in section), verdict
        return f"{count}; blocked={r.blocked}; rows {got}"
    case("The 10-porutham card matches the reference", porutham)

    def note_on_saved_time():
        d.tap("Kundli", wait=4, last=True)
        want = expected_birth_lines(birth(profile))
        got = note_lines(d)
        assert got == want, f"screen {got} vs reference {want}"
        return f"{profile['hour']:02d}:{profile['minute']:02d} → {want or 'no note'}"
    case("The birth-time note on the saved chart matches the reference", note_on_saved_time)

    def note_near_edge():
        b = birth(profile)
        t = near_edge_time(b)
        d.tap("Edit birth details", wait=3)
        d.scroll_to("Place of birth")
        tnode = next(n for n in d.nodes() if TIME.fullmatch(n["text"].strip()))
        d.adb("shell", "input", "tap", *map(str, tnode["center"]))
        time.sleep(2)
        pick_time(d, t.hour % 12 or 12, t.minute)
        d.scroll_to("Cast Kundli")
        d.tap("Cast Kundli", wait=6)
        saved = saved_profile(d)
        assert (saved["hour"], saved["minute"]) == (t.hour, t.minute), f"saved {saved['hour']}:{saved['minute']}"
        want = expected_birth_lines(birth(saved))
        assert any(x.startswith("Your lagna is near") for x in want), want
        got = note_lines(d)
        assert got == want, f"screen {got} vs reference {want}"
        return f"{t:%H:%M} → {want}"
    case("Moving the birth time near a lagna edge shows the minutes", note_near_edge)

    d.adb("shell", "settings", "put", "global", "auto_time", "1")
    with open(os.path.join(run, "results.md"), "w") as fh:
        fh.write(f"# Release 1.5 depth check — {serial}\n\n| Case | Result | Detail |\n|---|---|---|\n")
        for n, r, detail in results:
            fh.write(f"| {n} | {r} | {detail} |\n")
    for n, r, detail in results:
        print(f"{r}  {n}  {detail}")
    print(run)
    sys.exit(0 if all(r == "PASS" for _, r, _ in results) else 1)


if __name__ == "__main__":
    main(sys.argv[1])
