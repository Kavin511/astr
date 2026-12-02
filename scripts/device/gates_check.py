"""Scripted check of the Remote Config Premium switches for porutham, good hours and the partner checklist.

Usage: engine/.venv/bin/python scripts/device/gates_check.py <adb-serial>
Drives the app through LoopDrive (loop.LoopDevice, Appium/UiAutomator2). Needs a rootable emulator and a
debug build: debug builds read booleans from shared_prefs/rc_debug_overrides.xml before Remote Config,
which is how each case sets a switch. Oracles: the overrides file the app reads (written and read back
as root), the planner database, and what the screen offers (results vs the unlock button).
Writes scripts/device/runs/<timestamp>-gates/results.md plus a screenshot per case.
"""
import datetime
import os
import re
import sys
import tempfile
import time

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
from ask_check import enter_birth, onboard  # noqa: E402
from loop import LoopDevice  # noqa: E402
from planner_check import open_planner, sql, wait_loaded  # noqa: E402
from ui import PKG  # noqa: E402

FLAGS = ("porutham_premium", "good_hours_premium", "partner_checklist_premium")
PREFS = f"/data/data/{PKG}/shared_prefs/rc_debug_overrides.xml"
DATE = re.compile(r"\w{3}, \d{1,2} \w{3,4} \d{4}")


def set_flags(d, value):
    body = "<?xml version='1.0' encoding='utf-8' standalone='yes' ?>\n<map>\n" + "".join(
        f'    <boolean name="{f}" value="{str(value).lower()}" />\n' for f in FLAGS) + "</map>\n"
    with tempfile.NamedTemporaryFile("w", suffix=".xml", delete=False) as fh:
        fh.write(body)
    d.adb("push", fh.name, PREFS)
    os.unlink(fh.name)
    uid = d.adb("shell", "stat", "-c", "%u", f"/data/data/{PKG}").strip()
    d.adb("shell", "chown", f"{uid}:{uid}", PREFS)
    d.adb("shell", "chmod", "660", PREFS)
    d.adb("shell", "am", "force-stop", PKG)
    d.adb("shell", "am", "start", "-n", f"{PKG}/com.astroveda.app.MainActivity")
    d.wait_for("Your day", timeout=40)
    saved = d.adb("shell", "cat", PREFS)
    assert all(f'name="{f}" value="{str(value).lower()}"' in saved for f in FLAGS), saved


def open_match_and_check(d):
    d.tap("Match", wait=3, last=True)
    for _ in range(3):
        d.swipe(up=False)
    d.tap("Partner checklist", wait=2)


def field(d, label, bride):
    """The groom's or the bride's form control: above or below the Bride header, scrolling down to find it."""
    for _ in range(10):
        nodes = d.nodes()
        header = next((n["center"][1] for n in nodes if n["text"] == "Bride"), None)
        hits = [n for n in nodes if n["text"] == label and (
            (header is not None and (n["center"][1] > header if bride else n["center"][1] < header))
            or (header is None and not bride))]
        if hits:
            return hits[0]
        d.swipe(up=bride or header is None)
    raise AssertionError(f"{'bride' if bride else 'groom'} {label!r} not found")


def fill_partner(d, mmddyyyy, bride):
    for _ in range(6):
        d.swipe(up=False)
    d.tap_xy(*field(d, "Select date", bride)["center"])
    time.sleep(2)
    d.tap("Switch to text input mode", wait=1)
    d.adb("shell", "input", "text", mmddyyyy)
    time.sleep(1)
    d.tap("OK", wait=2)
    d.tap_xy(*field(d, "Select time", bride)["center"])
    time.sleep(2)
    d.tap("AM", wait=1)
    d.tap("6 o'clock", wait=1)
    d.tap("45 minutes", wait=1)
    d.tap("OK", wait=2)
    d.tap_xy(*field(d, "Place of birth", bride)["center"])
    time.sleep(1)
    for ch in "Madurai":
        d.adb("shell", "input", "text", ch)
        time.sleep(0.3)
    time.sleep(3)
    if "mInputShown=true" in d.adb("shell", "dumpsys", "input_method"):
        d.back(wait=1)
    d.tap("Tamil Nadu", wait=2)


def porutham_card(d):
    d.scroll_to("Check Compatibility")
    d.tap("Check Compatibility", wait=4)
    d.scroll_to("Tamil porutham (10)")
    for _ in range(2):
        d.swipe(up=True)
    return [n["text"] for n in d.nodes() if n["text"]]


def first_day_hours(d):
    open_planner(d)
    wait_loaded(d)
    node = None
    for _ in range(12):
        node = next((n for n in d.nodes() if DATE.fullmatch(n["text"])), None)
        if node:
            break
        d.swipe(up=True)
    assert node, "no best day on screen"
    d.tap_xy(*node["center"])
    time.sleep(4)
    texts = [n["text"] for n in d.nodes() if n["text"]]
    if not {"Good hours", "See the good hours with Premium"} & set(texts):
        d.swipe(up=True)
        texts += [n["text"] for n in d.nodes() if n["text"]]
    return texts


def main(serial):
    d = LoopDevice(serial)
    d.adb("root", check=False)
    time.sleep(2)
    run = os.path.join(HERE, "runs", datetime.datetime.now().strftime("%Y%m%d-%H%M%S") + "-gates")
    os.makedirs(run)
    results = []

    def case(name, fn):
        try:
            results.append((name, "PASS", fn() or ""))
        except Exception as e:  # noqa: BLE001 — every failure is a case result
            results.append((name, "FAIL", f"{type(e).__name__}: {e}"))
        d.screenshot(os.path.join(run, re.sub(r"\W+", "_", name)[:60] + ".png"))

    def fresh(flags):
        onboard(d)
        d.tap("Today", wait=3, last=True)
        enter_birth(d)
        open_planner(d)
        d.tap("Add a goal", wait=2)
        d.tap("Get married", wait=1)
        d.tap("Add", wait=3, last=True)
        wait_loaded(d)
        set_flags(d, flags)

    try:
        d.adb("shell", "settings", "put", "global", "auto_time", "0")
        d.adb("shell", "date", "120110002026.00")

        def all_on_locks():
            fresh(True)
            open_match_and_check(d)
            assert d.find("Unlock the checklist with Premium"), "checklist not locked"
            assert not d.find("Start with suggestions"), "checklist content shown while locked"
            fill_partner(d, "03141994", bride=False)
            fill_partner(d, "11021996", bride=True)
            texts = porutham_card(d)
            assert "See all ten poruthams with Premium" in texts, "porutham not locked"
            assert "Dina" not in texts and not any(t.endswith(" of 10 match") for t in texts), "porutham results shown"
            d.tap("See all ten poruthams with Premium", wait=3)
            assert d.find("Pushya Premium"), "unlock did not open the paywall"
            d.back(wait=2)
            hours = first_day_hours(d)
            assert "See the good hours with Premium" in hours, "good hours not locked"
            assert "Good hours" not in hours, "good hours shown while locked"
            return "checklist, porutham and good hours each show their unlock; porutham's opens the paywall"
        case("Switches on lock all three for a free user", all_on_locks)

        def all_off_opens():
            fresh(False)
            open_match_and_check(d)
            assert d.find("Start with suggestions"), "checklist still locked"
            d.tap("Start with suggestions", wait=3)
            assert sql(d, "SELECT COUNT(*) FROM partner_criterion") == [["10"]]
            for _ in range(4):
                d.swipe(up=False)
            d.tap("Partner checklist", wait=2)
            fill_partner(d, "03141994", bride=False)
            fill_partner(d, "11021996", bride=True)
            texts = porutham_card(d)
            assert "Dina" in texts and any(t.endswith(" of 10 match") for t in texts), "porutham results missing"
            assert "See all ten poruthams with Premium" not in texts
            hours = first_day_hours(d)
            assert "Good hours" in hours and "See the good hours with Premium" not in hours, "good hours missing"
            return "all three open again; checklist saved 10 suggestions"
        case("Switches off open all three", all_off_opens)
    finally:
        d.adb("shell", f"rm -f {PREFS}", check=False)
        d.adb("shell", "settings", "put", "global", "auto_time", "1")
        d.close()

    with open(os.path.join(run, "results.md"), "w") as fh:
        fh.write(f"# Premium switches check (LoopDrive) — {serial}\n\n| Case | Result | Detail |\n|---|---|---|\n")
        for n, r, detail in results:
            fh.write(f"| {n} | {r} | {detail} |\n")
    for n, r, detail in results:
        print(f"{r}  {n}  {detail}")
    print(run)
    sys.exit(0 if all(r == "PASS" for _, r, _ in results) else 1)


if __name__ == "__main__":
    main(sys.argv[1])
