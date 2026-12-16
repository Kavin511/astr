"""Capture raw store screens for several app languages in one run.

Usage: python3 -I scripts/store/capture_language_set.py <adb-serial> <labels.json> <out-root> <lang> [<lang>...]
Onboards once in English with the made-up demo profile (Ravi, 12 Aug 1992, 6:45 am, Madurai),
then for each language switches the app language and writes <out-root>/<lang>/raw-{today,
panchang,week,chart,match,languages}.png. <labels.json> maps each language to the app's own
labels (see the extractor in the commit that added this script).
"""
import json
import os
import shutil
import sys
import time

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(HERE, "..", "device"))
sys.path.insert(0, HERE)
from ask_check import enter_birth, hide_kb, slow  # noqa: E402
from capture_screens import bring, top  # noqa: E402
from ui import PKG, Device  # noqa: E402

GROOM = ("Ravi", "08121992", 6, 45, "Madurai")
BRIDE = ("Priya", "02031995", 9, 30, "Chennai")


def onboard_english(d, out_root):
    d.adb("shell", "pm", "clear", PKG)
    d.adb("shell", "am", "start", "-n", f"{PKG}/com.astroveda.app.MainActivity")
    d.wait_for("English, English", timeout=60)
    d.screenshot(os.path.join(out_root, "raw-languages.png"))
    d.tap("English, English", wait=3)
    d.scroll_to("Agree & continue")
    d.tap("Agree & continue", wait=4)
    if d.find("Don't allow"):
        d.tap("Don't allow", wait=2)
    enter_birth(d)


def switch_language(d, current_native, target_native):
    top(d)
    d.tap(current_native, wait=2)
    d.tap(target_native, wait=4)


def tap_nth(d, label, which):
    d.scroll_to(label)
    ns = [n for n in d.nodes() if n["text"] == label or n["desc"] == label]
    n = ns[0] if which == "first" else ns[-1]
    d.adb("shell", "input", "tap", *map(str, n["center"]))
    time.sleep(1.5)


def person(d, L, which, name, mmddyyyy, hour, minute, city):
    tap_nth(d, L["name"], which)
    slow(d, name)
    hide_kb(d)
    tap_nth(d, L["date"], "first")
    d.tap("Switch to text input mode", wait=1)
    d.adb("shell", "input", "text", mmddyyyy)
    time.sleep(1)
    d.tap(L["ok"], wait=2)
    tap_nth(d, L["time"], "first")
    d.tap("AM", wait=1)
    d.tap(f"{hour} o'clock", wait=1)
    d.tap(f"{minute} minutes", wait=1)
    d.tap(L["ok"], wait=2)
    tap_nth(d, L["place"], which)
    slow(d, city)
    time.sleep(3)
    hide_kb(d)
    n = [x for x in d.nodes() if x["text"] == "Tamil Nadu"][0]
    d.adb("shell", "input", "tap", *map(str, n["center"]))
    time.sleep(2)


def capture(d, L, out):
    os.makedirs(out, exist_ok=True)
    shot = lambda k: d.screenshot(os.path.join(out, f"raw-{k}.png"))
    d.tap(L["today"], wait=3, last=True)
    top(d)
    time.sleep(1)
    shot("today")
    bring(d, L["tithi"])
    shot("panchang")
    d.tap(L["readings"], wait=3, last=True)
    top(d)
    d.tap(L["week"], wait=5)
    shot("week")
    d.tap(L["kundli"], wait=4, last=True)
    top(d)
    d.tap(L["chart"], wait=3)
    d.swipe()
    time.sleep(1)
    shot("chart")
    d.tap(L["match"], wait=3, last=True)
    top(d)
    person(d, L, "first", *GROOM)
    person(d, L, "last", *BRIDE)
    d.scroll_to(L["check"])
    d.tap(L["check"], wait=6)
    bring(d, "28.5", y_target=520)
    shot("match")


def main(serial, labels_path, out_root, *langs):
    d = Device(serial)
    labels = json.load(open(labels_path, encoding="utf-8"))
    os.makedirs(out_root, exist_ok=True)
    onboard_english(d, out_root)
    current = "English"
    for lang in langs:
        L = labels[lang]
        switch_language(d, current, L["native"])
        current = L["native"]
        capture(d, L, os.path.join(out_root, lang))
        shutil.copy(os.path.join(out_root, "raw-languages.png"), os.path.join(out_root, lang, "raw-languages.png"))
        print("captured", lang)


if __name__ == "__main__":
    main(*sys.argv[1:])
