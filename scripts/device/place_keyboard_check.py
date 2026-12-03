"""Picking a birth place while the keyboard is open (the owner could not reach the suggestions).

Usage: engine/.venv/bin/python scripts/device/place_keyboard_check.py <adb-serial> <label>
Drives the app through LoopDrive (loop.LoopDevice). Opens Match, types a city into the groom's place
field and, WITHOUT closing the keyboard, taps the suggestion like a user would. Oracles: the IME is shown
(dumpsys input_method) at the moment of the tap, the suggestion's bounds sit above the keyboard's top
edge, and afterwards the field holds the chosen city. Writes scripts/device/runs/<timestamp>-placekb/.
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


def ime_top(d):
    out = d.adb("shell", "dumpsys", "window", "InputMethod")
    frame = re.search(r" frame=\[\d+,(\d+)\]", out)
    visible = re.search(r"mGivenVisibleInsets=\[\d+,(\d+)\]", out)
    return int(frame.group(1)) + int(visible.group(1)) if frame and visible else None


def main(serial, label):
    d = LoopDevice(serial)
    run = os.path.join(HERE, "runs", datetime.datetime.now().strftime("%Y%m%d-%H%M%S") + f"-placekb-{label}")
    os.makedirs(run)
    results = []

    def case(name, fn):
        try:
            results.append((name, "PASS", fn() or ""))
        except Exception as e:  # noqa: BLE001 — every failure is a case result
            results.append((name, "FAIL", f"{type(e).__name__}: {e}"))
        d.screenshot(os.path.join(run, re.sub(r"\W+", "_", name)[:60] + ".png"))

    try:
        d.adb("shell", "am", "force-stop", PKG)
        d.adb("shell", "am", "start", "-n", f"{PKG}/com.astroveda.app.MainActivity")
        time.sleep(6)
        d.tap("Match", wait=3, last=True)

        def pick_with_keyboard_up():
            for _ in range(10):
                if d.find("Place of birth"):
                    break
                d.swipe(up=True)
            field = d.find("Place of birth")
            d.tap_xy(*field["center"])
            time.sleep(1)
            for ch in "Madurai":
                d.adb("shell", "input", "text", ch)
                time.sleep(0.3)
            time.sleep(3)
            assert "mInputShown=true" in d.adb("shell", "dumpsys", "input_method"), "keyboard not shown"
            top = ime_top(d)
            hit = next((n for n in d.nodes() if n["text"] == "Tamil Nadu"), None)
            assert hit, "no 'Madurai / Tamil Nadu' suggestion in the view while typing"
            assert top is None or hit["center"][1] < top, f"suggestion at y={hit['center'][1]} is under the keyboard (top {top})"
            d.tap_xy(*hit["center"])
            time.sleep(2)
            picked = [n["text"] for n in d.nodes() if "Madurai, Tamil Nadu" in n["text"]]
            assert picked, "field does not show the picked city"
            return f"suggestion at y={hit['center'][1]} above keyboard top {top}; field shows {picked[0]!r}"
        case("A suggestion can be tapped with the keyboard open", pick_with_keyboard_up)
    finally:
        d.close()

    with open(os.path.join(run, "results.md"), "w") as fh:
        fh.write(f"# Place picker with keyboard (LoopDrive) — {serial} — {label}\n\n| Case | Result | Detail |\n|---|---|---|\n")
        for n, r, detail in results:
            fh.write(f"| {n} | {r} | {detail} |\n")
    for n, r, detail in results:
        print(f"{r}  {n}  {detail}")
    print(run)
    sys.exit(0 if all(r == "PASS" for _, r, _ in results) else 1)


if __name__ == "__main__":
    main(sys.argv[1], sys.argv[2])
