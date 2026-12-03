"""Scripted check of the life timeline (calendar + dasha tree) on a debug build.

Usage: engine/.venv/bin/python scripts/device/timeline_check.py <adb-serial>
Drives the app through LoopDrive (loop.LoopDevice). Needs a rootable emulator: the clock is set to
1 Dec 2026 10:00 IST and a made-up profile (Madurai) is onboarded and read back from the DataStore.
Oracle: the independent pyswisseph dasha walker in engine/export_timing_golden.py (maha -> antar ->
pratyantar), evaluated at noon on the 15th of each month in IST, and its maha list for the tree.
Writes scripts/device/runs/<timestamp>-timeline/results.md plus a screenshot per case.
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
from ask_check import enter_birth, onboard  # noqa: E402
from good_for_check import saved_profile  # noqa: E402
from loop import LoopDevice  # noqa: E402
from ui import PKG  # noqa: E402

IST = ZoneInfo("Asia/Kolkata")
YEAR = 2026
MONTHS = ["Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sept", "Oct", "Nov", "Dec"]


def reference(profile):
    b = dict(y=profile["year"], mo=profile["month"], d=profile["day"], h=profile["hour"], mi=profile["minute"],
             tz=profile["tz"], lat=profile["lat"], lon=profile["lon"])
    jd, _, planets = ref.natal(b)
    return ref.dasha(planets["Moon"], jd, jd, jd + 125 * 365.25)


def at(iso):
    return datetime.datetime.fromisoformat(iso.replace("Z", "+00:00"))


def lords_on(nodes, when):
    return next(n["lords"] for n in nodes if n["level"] == 3 and at(n["start"]) <= when < at(n["end"]))


def open_timeline(d):
    d.tap("Today", wait=3, last=True)
    for _ in range(14):
        if d.find("Life timeline"):
            break
        d.swipe(up=True)
    time.sleep(1.5)
    d.tap("Life timeline", wait=8)


def main(serial):
    d = LoopDevice(serial)
    d.adb("root", check=False)
    time.sleep(2)
    run = os.path.join(HERE, "runs", datetime.datetime.now().strftime("%Y%m%d-%H%M%S") + "-timeline")
    os.makedirs(run)
    results = []

    def case(name, fn):
        try:
            results.append((name, "PASS", fn() or ""))
        except Exception as e:  # noqa: BLE001 — every failure is a case result
            results.append((name, "FAIL", f"{type(e).__name__}: {e}"))
        d.screenshot(os.path.join(run, re.sub(r"\W+", "_", name)[:60] + ".png"))

    try:
        d.adb("shell", "settings", "put", "global", "auto_time", "0")
        d.adb("shell", "date", "120110002026.00")
        onboard(d)
        d.tap("Today", wait=3, last=True)
        enter_birth(d)
        profile = saved_profile(d)
        nodes = reference(profile)
        open_timeline(d)

        def months_match():
            got = {}
            for _ in range(14):
                texts = [n["text"] for n in d.nodes() if n["text"]]
                for i, t in enumerate(texts[:-1]):
                    if t in MONTHS and t not in got and texts[i + 1].count("–") == 2:
                        got[t] = texts[i + 1]
                if len(got) == 12:
                    break
                d.swipe(up=True)
            want = {}
            for m, label in enumerate(MONTHS, start=1):
                w = datetime.datetime(YEAR, m, 15, 12, tzinfo=IST).astimezone(datetime.timezone.utc)
                want[label] = "–".join(lords_on(nodes, w))
            assert len(got) == 12, f"saw {len(got)} month rows: {sorted(got)}"
            bad = {k: (got[k], want[k]) for k in want if got[k] != want[k]}
            assert not bad, f"screen vs reference: {bad}"
            return f"all 12 months of {YEAR} match the reference pratyantar, e.g. Jan {got['Jan']}, Dec {got['Dec']}"
        case("Every month shows the reference maha–antar–pratyantar", months_match)

        def reading_opens():
            first = None
            for _ in range(14):
                first = next((n for n in d.nodes() if n["text"].count("–") == 2), None)
                if first:
                    break
                d.swipe(up=False)
            assert first, "no month row on screen"
            d.tap_xy(*first["center"])
            time.sleep(2)
            for _ in range(4):
                if d.find("Read this period"):
                    break
                d.swipe(up=True)
            time.sleep(1)
            d.tap("Read this period", wait=6)
            texts = [n["text"] for n in d.nodes() if n["text"]]
            verdicts = ["A strong stretch.", "A supportive stretch.", "A mixed stretch.", "A stretch to pace yourself.",
                        "A testing stretch. Go easy on big commitments."]
            hit = next((t for t in texts if t in verdicts), None)
            assert hit, f"no verdict line: {texts[:30]}"
            assert d.adb("shell", "pidof", PKG).strip(), "app process died"
            return f"reading shows {hit!r}"
        case("A month's antardasha reading opens", reading_opens)

        def next_year_locked():
            _, h = d.size()
            row = None
            for _ in range(40):
                row = d.find(f"{YEAR + 1} · Age", exact=False)
                if row and row["center"][1] < h * 0.6:
                    break
                d.nudge(500)
            assert row, "next year row not found"
            d.tap_xy(*row["center"])
            time.sleep(2)
            assert d.find("See every year with Premium"), "next year is not locked for a free user"
            return f"{YEAR + 1} shows the Premium unlock"
        case("Other years are behind Premium for a free user", next_year_locked)

        def tree_matches():
            for _ in range(30):
                d.swipe(up=False)
                if d.find("Dasha periods"):
                    break
            d.tap("Dasha periods", wait=6)
            texts = [n["text"] for n in d.nodes() if n["text"]]
            mahas = [n for n in nodes if n["level"] == 1]
            fmt = lambda iso: at(iso).astimezone(IST).date()
            checked = 0
            for m in mahas[:3]:
                i = texts.index(m["lords"][0])
                s, e = texts[i + 1].split(" – ")
                p = lambda x: datetime.datetime.strptime(x.replace("Sept", "Sep"), "%d %b %Y").date()
                assert abs((p(s) - fmt(m["start"])).days) <= 1 and abs((p(e) - fmt(m["end"])).days) <= 1, (texts[i + 1], m)
                checked += 1
            return f"first {checked} mahas match the reference: " + ", ".join(m["lords"][0] for m in mahas[:3])
        case("The dasha tree lists the reference mahas with dates", tree_matches)
    finally:
        d.adb("shell", "settings", "put", "global", "auto_time", "1")
        d.close()

    with open(os.path.join(run, "results.md"), "w") as fh:
        fh.write(f"# Life timeline check (LoopDrive) — {serial}\n\n| Case | Result | Detail |\n|---|---|---|\n")
        for n, r, detail in results:
            fh.write(f"| {n} | {r} | {detail} |\n")
    for n, r, detail in results:
        print(f"{r}  {n}  {detail}")
    print(run)
    sys.exit(0 if all(r == "PASS" for _, r, _ in results) else 1)


if __name__ == "__main__":
    main(sys.argv[1])
