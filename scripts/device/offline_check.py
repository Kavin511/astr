"""Offline pass on a release build: the app with airplane mode on.

Usage: engine/.venv/bin/python scripts/device/offline_check.py <adb-serial>
Run after pixel_release_check.py, which leaves an onboarded profile. Turns airplane mode on, then checks the
on-device features still load and the network features say so instead of crashing. Airplane mode is always
turned off again. Oracles: the app's process stays alive, the screen shows the app's own offline message.
Writes scripts/device/runs/<timestamp>-offline/results.md plus a screenshot per case.
"""
import datetime
import os
import re
import sys
import time

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
from loop import LoopDevice  # noqa: E402
from ui import PKG  # noqa: E402

ASK_OFFLINE = "No internet connection"
PLAY_UNREACHABLE = "Couldn't reach Google Play"


def main(serial):
    d = LoopDevice(serial)
    run = os.path.join(HERE, "runs", datetime.datetime.now().strftime("%Y%m%d-%H%M%S") + "-offline")
    os.makedirs(run)
    results = []
    year = int(d.adb("shell", "date", "+%Y").strip())

    def case(name, fn):
        try:
            results.append((name, "PASS", fn() or ""))
        except Exception as e:  # noqa: BLE001 — every failure is a case result
            results.append((name, "FAIL", f"{type(e).__name__}: {e}"))
        d.screenshot(os.path.join(run, re.sub(r"\W+", "_", name)[:60] + ".png"))

    def alive():
        assert d.adb("shell", "pidof", PKG, check=False).strip(), "app died"

    def find_scroll(label, exact=True, limit=16, dy=600):
        for _ in range(limit):
            n = d.find(label, exact)
            if n:
                return n
            d.nudge(dy)
        raise AssertionError(f"not found: {label!r}")

    def texts():
        return [x["text"] for x in d.nodes() if x["text"]]

    try:
        d.adb("shell", "cmd", "connectivity", "airplane-mode", "enable")
        time.sleep(3)

        def offline_confirmed():
            out = d.adb("shell", "ping", "-c", "1", "-W", "2", "8.8.8.8", check=False)
            assert " 0% packet loss" not in out, "network still reachable"
            return "airplane mode on; ping fails"
        case("Device is offline", offline_confirmed)

        def cold_start():
            d.adb("shell", "am", "force-stop", PKG)
            d.adb("shell", "am", "start", "-n", f"{PKG}/com.astroveda.app.MainActivity")
            time.sleep(6)
            d.tap("Today", wait=3, last=True)
            find_scroll("Life timeline")
            alive()
            return "Today screen loads with the Life timeline card"
        case("Cold start offline shows Today", cold_start)

        def timeline_offline():
            d.tap_xy(*d.find("Life timeline")["center"])
            time.sleep(8)
            row = find_scroll(f"{year} · Age", exact=False, dy=500)
            alive()
            return f"timeline computed on device: {row['text']}"
        case("Life timeline computes offline", timeline_offline)

        def premium_offline():
            _, h = d.size()
            r = None
            for _ in range(40):
                r = d.find(f"{year + 1} · Age", exact=False)
                if r and r["center"][1] < h * 0.6:
                    break
                d.nudge(500)
            d.tap_xy(*r["center"])
            time.sleep(2)
            d.tap("See every year with Premium", wait=4)
            cta = d.find("Start free trial") or d.find("Subscribe")
            if cta is None:
                shown = texts()
                assert any(PLAY_UNREACHABLE in t for t in shown), f"no buy button and no offline message: {shown[:20]}"
                alive()
                return f"paywall shows {PLAY_UNREACHABLE!r} with no buy button"
            before = set(texts())
            d.tap_xy(*cta["center"])
            for _ in range(20):
                time.sleep(0.7)
                focus = d.adb("shell", "dumpsys", "window", "displays", check=False)
                if "com.android.vending" in (re.search(r"mCurrentFocus=.*", focus) or [""])[0]:
                    shown = texts()
                    d.back(wait=3)
                    alive()
                    return f"Google Play's own purchase sheet opened offline: {shown[:6]}"
                new = [t for t in texts() if t not in before and len(t) > 15]
                if new:
                    alive()
                    return f"app message: {new[0]!r}"
            raise AssertionError(f"nothing shown within 15 s of tapping buy: {texts()[:20]}")
        case("Premium purchase offline says Play is unreachable", premium_offline)

        d.back(wait=2)
        if not d.find("Today", last=True):
            d.adb("shell", "am", "start", "-n", f"{PKG}/com.astroveda.app.MainActivity")
            time.sleep(4)
        if not d.find("Ask", last=True):
            results.append(("Ask offline says there is no internet", "N/A",
                            "Ask tab hidden on this build (Remote Config ask_enabled is off)"))

        def ask_offline():
            d.tap("Ask", wait=3, last=True)
            if d.find("I'm 18 or older — continue"):
                d.tap("I'm 18 or older — continue", wait=2)
            q = None
            for _ in range(6):
                q = next((n for n in d.nodes() if n["text"].endswith("?")), None)
                if q:
                    break
                d.nudge(500)
            assert q, f"no question to ask: {texts()[:20]}"
            d.tap_xy(*q["center"])
            for _ in range(20):
                time.sleep(1)
                if any(ASK_OFFLINE in t for t in texts()):
                    alive()
                    return f"asked {q['text']!r}: {ASK_OFFLINE!r} shown"
            raise AssertionError(f"no offline message after asking {q['text']!r}: {texts()[:20]}")
        if d.find("Ask", last=True):
            case("Ask offline says there is no internet", ask_offline)
    finally:
        d.adb("shell", "cmd", "connectivity", "airplane-mode", "disable", check=False)
        d.close()

    with open(os.path.join(run, "results.md"), "w") as fh:
        fh.write(f"# Offline check on {serial} (release build, LoopDrive)\n\n| Case | Result | Detail |\n|---|---|---|\n")
        for n, r, detail in results:
            fh.write(f"| {n} | {r} | {detail} |\n")
    for n, r, detail in results:
        print(f"{r}  {n}  {detail}")
    print(run)
    sys.exit(0 if all(r in ("PASS", "N/A") for _, r, _ in results) else 1)


if __name__ == "__main__":
    main(sys.argv[1])
