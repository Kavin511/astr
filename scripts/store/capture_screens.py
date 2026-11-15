"""Capture raw Play Store screens from a device that already has a birth profile and a Match result.

Usage: python3 -I scripts/store/capture_screens.py <adb-serial> <out-dir> <labels-json>
<labels-json> maps the app's UI labels in the current language:
  {"today": "...", "readings": "...", "week": "...", "kundli": "...", "chart": "...", "tithi": "..."}
Writes raw-today, raw-panchang, raw-week, raw-chart (raw-profile, raw-match and raw-languages
are captured during onboarding and matching, which need typed input).
"""
import json
import os
import sys
import time

sys.path.insert(0, os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "device"))
from ui import Device  # noqa: E402


def top(d, n=5):
    for _ in range(n):
        d.swipe(up=False)


def bring(d, label, y_target=420):
    d.scroll_to(label)
    for _ in range(4):
        dy = d.find(label)["center"][1] - y_target
        if dy < 60:
            return
        step = min(dy, 1200)
        d.adb("shell", "input", "swipe", "540", str(500 + step), "540", "500", "1500")
        time.sleep(1.5)


def main(serial, out, labels):
    d = Device(serial)
    L = json.loads(labels)
    shot = lambda k: d.screenshot(os.path.join(out, f"raw-{k}.png"))

    d.tap(L["today"], wait=3, last=True); top(d); time.sleep(1); shot("today")
    bring(d, L["tithi"]); shot("panchang")

    d.tap(L["readings"], wait=3, last=True); top(d)
    d.tap(L["week"], wait=5); shot("week")

    d.tap(L["kundli"], wait=4, last=True); top(d)
    d.tap(L["chart"], wait=3); d.swipe(); time.sleep(1); shot("chart")
    print("captured into", out)


if __name__ == "__main__":
    main(*sys.argv[1:4])
