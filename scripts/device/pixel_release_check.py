"""Release check of the Play-installed build on a real phone (no root, release build).

Usage: engine/.venv/bin/python scripts/device/pixel_release_check.py <adb-serial>
Drives the app through LoopDrive (loop.LoopDevice). Onboards a made-up profile (12 Aug 1992, 6:45 am,
Madurai: the atlas's top-ranked Madurai, 9.919 N 78.11953 E). Release builds can't be read as root, so the
oracle for timing is the independent pyswisseph code (engine/export_timing_golden.py dasha walker and
kundli.porutham) computed from those same birth details; the device clock is the phone's own.
Writes scripts/device/runs/<timestamp>-pixel/results.md plus a screenshot per case.
"""
import datetime
import os
import re
import sys
import time
from zoneinfo import ZoneInfo

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
sys.path.insert(0, os.path.join(HERE, "..", "..", "engine"))
import export_timing_golden as ref  # noqa: E402
from kundli.porutham import PORUTHAM_NAMES, compute_porutham  # noqa: E402
from ask_check import hide_kb, onboard, slow  # noqa: E402
from loop import LoopDevice  # noqa: E402
from place_keyboard_check import ime_top  # noqa: E402
from ui import PKG  # noqa: E402

IST = ZoneInfo("Asia/Kolkata")
LAT, LON = 9.919, 78.11953
PROFILE = dict(y=1992, mo=8, d=12, h=6, mi=45, tz="Asia/Kolkata", lat=LAT, lon=LON)
MONTHS = ["Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sept", "Oct", "Nov", "Dec"]
GRADES = {"MATCH": "Match", "PARTIAL": "Partly", "NO": "No"}


def tap_any(d, labels, wait=1.0):
    for label in labels:
        if d.find(label):
            d.tap(label, wait=wait)
            return
    raise AssertionError(f"none on screen: {labels}")


def pick_morning(d, hour, minute):
    tap_any(d, ["AM", "a.m.", "am"])
    d.tap(f"{hour} o'clock", wait=1)
    d.tap(f"{minute} minutes", wait=1)
    d.tap("OK", wait=2)


def enter_date(d, node, day, month, year):
    """Types a date in the phone's own order (en-US is MM/DD, India and most others DD/MM) and checks the form."""
    d.tap_xy(*node["center"])
    time.sleep(2)
    d.tap("Switch to text input mode", wait=1)
    locale = d.adb("shell", "getprop", "persist.sys.locale").strip() or d.adb("shell", "getprop", "ro.product.locale").strip()
    us = locale.endswith("US")
    d.adb("shell", "input", "text", f"{month:02d}{day:02d}{year}" if us else f"{day:02d}{month:02d}{year}")
    time.sleep(1)
    d.tap("OK", wait=2)
    shown = datetime.date(year, month, day).strftime("%-d %b %Y").replace("Sep ", "Sept ")
    assert d.find(shown), f"form does not show {shown}"


def enter_birth(d):
    d.scroll_to("Select date")
    enter_date(d, d.find("Select date"), 12, 8, 1992)
    d.tap("Select time", wait=2)
    pick_morning(d, 6, 45)
    d.scroll_to("Place of birth")
    d.tap("Place of birth", wait=1)
    slow(d, "Madurai")
    time.sleep(3)
    hide_kb(d)
    d.tap_xy(*[x for x in d.nodes() if x["text"] == "Tamil Nadu"][0]["center"])
    time.sleep(2)
    d.scroll_to("Get my readings")
    d.tap("Get my readings", wait=8)
    d.scroll_to("Continue")
    d.tap("Continue", wait=3)
    if d.find("Not now"):
        d.tap("Not now", wait=3)


def at(iso):
    return datetime.datetime.fromisoformat(iso.replace("Z", "+00:00"))


def main(serial):
    d = LoopDevice(serial)
    run = os.path.join(HERE, "runs", datetime.datetime.now().strftime("%Y%m%d-%H%M%S") + "-pixel")
    os.makedirs(run)
    results = []

    def case(name, fn):
        try:
            results.append((name, "PASS", fn() or ""))
        except Exception as e:  # noqa: BLE001 — every failure is a case result
            results.append((name, "FAIL", f"{type(e).__name__}: {e}"))
        d.screenshot(os.path.join(run, re.sub(r"\W+", "_", name)[:60] + ".png"))

    jd, _, planets = ref.natal(PROFILE)
    nodes = ref.dasha(planets["Moon"], jd, jd, jd + 125 * 365.25)
    year = int(d.adb("shell", "date", "+%Y").strip())

    def find_scroll(label, exact=True, limit=16):
        for _ in range(limit):
            n = d.find(label, exact)
            if n:
                return n
            d.nudge(600)
        raise AssertionError(f"not found: {label!r}")

    try:
        def installed_from_play():
            out = d.adb("shell", "dumpsys", "package", PKG)
            code = re.search(r"versionCode=(\d+)", out).group(1)
            src = re.search(r"installerPackageName=(\S+)", out).group(1)
            assert code == "8" and src == "com.android.vending", (code, src)
            return f"versionCode {code} from {src}"
        case("1.2.0 (8) is installed from Play", installed_from_play)

        onboard(d)
        d.tap("Today", wait=3, last=True)
        enter_birth(d)

        def timeline_months():
            d.tap("Today", wait=3, last=True)
            time.sleep(1)
            n = find_scroll("Life timeline")
            time.sleep(1)
            d.tap_xy(*d.find("Life timeline")["center"])
            time.sleep(8)
            got = {}
            for _ in range(16):
                texts = [x["text"] for x in d.nodes() if x["text"]]
                for i, t in enumerate(texts[:-1]):
                    if t in MONTHS and t not in got and texts[i + 1].count("–") == 2:
                        got[t] = texts[i + 1]
                if len(got) == 12:
                    break
                d.nudge(600)
            want = {}
            for m, label in enumerate(MONTHS, start=1):
                w = datetime.datetime(year, m, 15, 12, tzinfo=IST).astimezone(datetime.timezone.utc)
                want[label] = "–".join(next(x["lords"] for x in nodes if x["level"] == 3 and at(x["start"]) <= w < at(x["end"])))
            assert len(got) == 12, f"saw {sorted(got)}"
            bad = {k: (got[k], want[k]) for k in want if got[k] != want[k]}
            assert not bad, bad
            return f"all 12 months of {year} match the reference, e.g. Dec {got['Dec']}"
        case("Life timeline: every month's maha–antar–pratyantar", timeline_months)

        def antar_reading():
            row = None
            for _ in range(16):
                row = next((x for x in d.nodes() if x["text"].count("–") == 2), None)
                if row:
                    break
                d.nudge(-600)
            d.tap_xy(*row["center"])
            time.sleep(2)
            find_scroll("Read this period")
            time.sleep(1)
            d.tap("Read this period", wait=6)
            d.nudge(600)
            verdicts = ["A strong stretch.", "A supportive stretch.", "A mixed stretch.", "A stretch to pace yourself.",
                        "A testing stretch. Go easy on big commitments."]
            texts = [x["text"] for x in d.nodes() if x["text"]]
            hit = next((t for t in texts if t in verdicts), None)
            assert hit, texts[:30]
            assert d.adb("shell", "pidof", PKG).strip(), "app died"
            return f"{row['text']}: {hit!r}"
        case("Antardasha reading opens", antar_reading)

        def next_year_locked():
            _, h = d.size()
            r = None
            for _ in range(40):
                r = d.find(f"{year + 1} · Age", exact=False)
                if r and r["center"][1] < h * 0.6:
                    break
                d.nudge(500)
            d.tap_xy(*r["center"])
            time.sleep(2)
            assert d.find("See every year with Premium"), "not locked"
            return f"{year + 1} asks for Premium"
        case("Later years are behind Premium for a free user", next_year_locked)

        def dasha_tree():
            for _ in range(40):
                if d.find("Dasha periods"):
                    break
                d.nudge(-800)
            d.tap("Dasha periods", wait=6)
            texts = [x["text"] for x in d.nodes() if x["text"]]
            mahas = [x for x in nodes if x["level"] == 1][:3]
            day = lambda iso: at(iso).astimezone(IST).date()
            p = lambda s: datetime.datetime.strptime(s.replace("Sept", "Sep"), "%d %b %Y").date()
            for m in mahas:
                i = texts.index(m["lords"][0])
                s, e = texts[i + 1].split(" – ")
                assert abs((p(s) - day(m["start"])).days) <= 1 and abs((p(e) - day(m["end"])).days) <= 1, (texts[i + 1], m)
            return "mahas " + ", ".join(m["lords"][0] for m in mahas) + " match the reference dates"
        case("Dasha view lists the reference mahas", dasha_tree)

        def place_with_keyboard_and_porutham():
            d.back(wait=2)
            d.tap("Match", wait=3, last=True)
            groom = dict(y=1994, mo=3, d=14, h=6, mi=45, tz="Asia/Kolkata", lat=LAT, lon=LON)
            bride = dict(y=1996, mo=11, d=2, h=6, mi=45, tz="Asia/Kolkata", lat=LAT, lon=LON)
            details = []
            for who, (dd, mm, yy) in (("groom", (14, 3, 1994)), ("bride", (2, 11, 1996))):
                enter_date(d, find_scroll("Select date"), dd, mm, yy)
                n = find_scroll("Select time")
                d.tap_xy(*n["center"]); time.sleep(2)
                pick_morning(d, 6, 45)
                fields = []
                for _ in range(16):
                    fields = [x for x in d.nodes() if x["text"] == "Place of birth"]
                    if fields:
                        break
                    d.nudge(600)
                d.tap_xy(*fields[-1]["center"]); time.sleep(1)
                for ch in "Madurai":
                    d.adb("shell", "input", "text", ch); time.sleep(0.3)
                time.sleep(3)
                assert "mInputShown=true" in d.adb("shell", "dumpsys", "input_method"), "keyboard not shown"
                top = ime_top(d)
                hit = next((x for x in d.nodes() if x["text"] == "Tamil Nadu"), None)
                assert hit, f"{who}: no suggestion visible while typing"
                assert top is None or hit["center"][1] < top, f"{who}: suggestion y={hit['center'][1]} under keyboard top {top}"
                d.tap_xy(*hit["center"]); time.sleep(2)
                details.append(f"{who} y={hit['center'][1]}<{top}")
                if "mInputShown=true" in d.adb("shell", "dumpsys", "input_method"):
                    d.back(wait=1)
            n = find_scroll("Check Compatibility")
            d.tap_xy(*n["center"]); time.sleep(4)
            find_scroll("Tamil porutham (10)")
            t = d.find("Tamil porutham (10)")
            d.nudge(t["center"][1] - 300)
            texts = [x["text"] for x in d.nodes() if x["text"]]
            sec = texts[texts.index("Tamil porutham (10)"):]
            gm, bm = ref.natal(groom)[2]["Moon"], ref.natal(bride)[2]["Moon"]
            r = compute_porutham(int(bm // ref.ARC), ref.sign(bm), int(gm // ref.ARC), ref.sign(gm))
            names = ["Dina", "Gana", "Mahendra", "Stree Deergha", "Yoni", "Rasi", "Rasi Adhipati", "Vasya", "Rajju", "Vedha"]
            got = [sec[sec.index(n) + 1] for n in names]
            want = [GRADES[r.results[n]] for n in PORUTHAM_NAMES]
            assert got == want, (got, want)
            return "; ".join(details) + f"; porutham {r.matches}/10 matches reference"
        case("Place picker with keyboard open, then 10-porutham vs reference", place_with_keyboard_and_porutham)

        def planner_hours():
            d.tap("Today", wait=3, last=True)
            n = find_scroll("Life planner")
            time.sleep(1)
            d.tap_xy(*d.find("Life planner")["center"]); time.sleep(3)
            d.tap("Add a goal", wait=2)
            d.tap("Get married", wait=1)
            d.tap("Add", wait=3, last=True)
            for _ in range(60):
                if not d.find("Finding your windows", exact=False):
                    break
                time.sleep(1)
            day = None
            for _ in range(16):
                day = next((x for x in d.nodes() if re.fullmatch(r"\w{3}, \d{1,2} \w{3,4} \d{4}", x["text"])), None)
                if day:
                    break
                d.nudge(600)
            assert day, "no best day shown"
            d.tap_xy(*day["center"]); time.sleep(4)
            texts = [x["text"] for x in d.nodes() if x["text"]]
            if "Good hours" not in texts:
                d.nudge(500)
                texts = [x["text"] for x in d.nodes() if x["text"]]
            assert "Good hours" in texts, "good hours not shown"
            rows = [t for t in texts if re.search(r" · (Best|Good)$", t)]
            return f"{day['text']}: {len(rows)} good-hour rows"
        case("Planner: goal windows and a best day's good hours", planner_hours)
    finally:
        d.close()

    with open(os.path.join(run, "results.md"), "w") as fh:
        fh.write(f"# Release check on {serial} (Play build, LoopDrive)\n\n| Case | Result | Detail |\n|---|---|---|\n")
        for n, r, detail in results:
            fh.write(f"| {n} | {r} | {detail} |\n")
    for n, r, detail in results:
        print(f"{r}  {n}  {detail}")
    print(run)
    sys.exit(0 if all(r == "PASS" for _, r, _ in results) else 1)


if __name__ == "__main__":
    main(sys.argv[1])
