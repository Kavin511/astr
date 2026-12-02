"""Scripted check of the partner checklist on Match, including the planner database upgrade (v1 -> v2).

Usage: engine/.venv/bin/python scripts/device/readiness_check.py <adb-serial> <old-v1-debug.apk> <new-debug.apk>
Needs a rootable emulator. Installs the old build, saves a planner goal, upgrades in place to the new
build and checks the goal survives and the partner_criterion table appears. Oracles are the app's Room
database (databases/planner.db via sqlite3 as root); screen text is used to find controls.
Writes scripts/device/runs/<timestamp>-readiness/results.md plus a screenshot per case.
"""
import datetime
import os
import re
import sys
import time

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
from ask_check import enter_birth, onboard  # noqa: E402
from planner_check import open_planner, sql, wait_loaded, wait_rows  # noqa: E402
from ui import PKG, Device  # noqa: E402

TITLE = "Partner checklist"


def open_checklist(d):
    d.tap("Match", wait=3, last=True)
    for _ in range(4):
        d.swipe(up=False)
    d.tap(TITLE, wait=2)


def main(serial, old_apk, new_apk):
    d = Device(serial)
    d.adb("root", check=False)
    time.sleep(2)
    run = os.path.join(HERE, "runs", datetime.datetime.now().strftime("%Y%m%d-%H%M%S") + "-readiness")
    os.makedirs(run)
    results = []

    def case(name, fn):
        try:
            results.append((name, "PASS", fn() or ""))
        except Exception as e:  # noqa: BLE001 — every failure is a case result
            results.append((name, "FAIL", f"{type(e).__name__}: {e}"))
        d.screenshot(os.path.join(run, re.sub(r"\W+", "_", name)[:60] + ".png"))

    d.adb("shell", "settings", "put", "global", "auto_time", "0")
    d.adb("shell", "date", "120110002026.00")
    d.adb("uninstall", PKG, check=False)
    d.adb("install", old_apk)
    onboard(d)
    d.tap("Today", wait=3, last=True)
    enter_birth(d)
    open_planner(d)
    d.tap("Add a goal", wait=2)
    d.tap("Get married", wait=1)
    d.tap("Add", wait=3, last=True)
    wait_loaded(d)

    def upgrade_keeps_goals():
        before = wait_rows(d, "SELECT kind FROM life_goal", 1)
        assert sql(d, "PRAGMA user_version") == [["1"]], sql(d, "PRAGMA user_version")
        d.adb("install", "-r", new_apk)
        d.adb("shell", "am", "start", "-n", f"{PKG}/com.astroveda.app.MainActivity")
        d.wait_for("Your day", timeout=40)
        open_checklist(d)
        assert sql(d, "PRAGMA user_version") == [["2"]], sql(d, "PRAGMA user_version")
        assert sql(d, "SELECT kind FROM life_goal") == before, "goal lost in the upgrade"
        assert sql(d, "SELECT COUNT(*) FROM goal_step") == [["3"]], "steps lost in the upgrade"
        assert sql(d, "SELECT COUNT(*) FROM partner_criterion") == [["0"]]
        return "v1 → v2: MARRIAGE goal and 3 steps kept, partner_criterion created"
    case("Upgrading keeps planner goals and adds the checklist table", upgrade_keeps_goals)

    def suggestions():
        d.tap("Start with suggestions", wait=3)
        rows = wait_rows(d, "SELECT section, position FROM partner_criterion ORDER BY position", 10)
        sections = [r[0] for r in rows]
        assert sections == ["MUST"] * 4 + ["PREFER"] * 2 + ["TEST"] * 4, sections
        assert [int(r[1]) for r in rows] == list(range(10))
        assert not d.find("Start with suggestions"), "suggest button still shown"
        return "10 suggestions saved: 4 must-haves, 2 preferences, 4 tests"
    case("Suggestions fill the three sections", suggestions)

    def tick_must():
        first = sql(d, "SELECT text FROM partner_criterion WHERE section='MUST' ORDER BY position LIMIT 1")[0][0]
        node = next(n for n in d.nodes() if n["text"] == first)
        d.adb("shell", "input", "tap", "140", str(node["center"][1]))
        time.sleep(2)
        assert sql(d, f"SELECT met FROM partner_criterion WHERE text='{first}'") == [["1"]], "tick not saved"
        assert d.find("Must-haves met: 1 / 4"), "progress line not updated"
        return f"ticked {first!r}; header shows 1 / 4"
    case("Ticking a must-have saves it and updates the count", tick_must)

    def add_preference():
        d.scroll_to("How I'll test it")
        nodes = d.nodes()
        top = next(n for n in nodes if n["text"] == "Preferences")["center"][1]
        bottom = next(n for n in nodes if n["text"] == "How I'll test it")["center"][1]
        field = next(n for n in nodes if n["text"] == "Add an item" and top < n["center"][1] < bottom)
        d.adb("shell", "input", "tap", *map(str, field["center"]))
        time.sleep(1)
        d.adb("shell", "input", "text", "Loves%sbooks")
        time.sleep(1)
        if "mInputShown=true" in d.adb("shell", "dumpsys", "input_method"):
            d.adb("shell", "input", "keyevent", "BACK")
            time.sleep(1)
        field = next(n for n in d.nodes() if n["text"] == "Loves books")
        add = min((n for n in d.nodes() if n["text"] == "Add"), key=lambda n: abs(n["center"][1] - field["center"][1]))
        d.adb("shell", "input", "tap", *map(str, add["center"]))
        rows = wait_rows(d, "SELECT section, position FROM partner_criterion WHERE text='Loves books'", 1)
        assert rows == [["PREFER", "10"]], rows
        return "'Loves books' saved under PREFER at position 10"
    case("A new preference is saved in its section", add_preference)

    def remove_item():
        d.scroll_to("Loves books")
        row = next(n for n in d.nodes() if n["text"] == "Loves books")
        w, _ = d.size()
        d.adb("shell", "input", "tap", str(w - 140), str(row["center"][1]))
        wait_rows(d, "SELECT id FROM partner_criterion WHERE text='Loves books'", 0)
        assert sql(d, "SELECT COUNT(*) FROM partner_criterion") == [["10"]]
        return "removed; 10 items left"
    case("Removing an item deletes it", remove_item)

    def survives_restart():
        d.adb("shell", "am", "force-stop", PKG)
        d.adb("shell", "am", "start", "-n", f"{PKG}/com.astroveda.app.MainActivity")
        d.wait_for("Your day", timeout=40)
        open_checklist(d)
        assert d.find("Must-haves met: 1 / 4"), "count lost after restart"
        assert sql(d, "SELECT COUNT(*) FROM partner_criterion WHERE met=1") == [["1"]]
        return "10 items and the tick kept after force-stop"
    case("The checklist survives an app restart", survives_restart)

    d.adb("shell", "settings", "put", "global", "auto_time", "1")
    with open(os.path.join(run, "results.md"), "w") as fh:
        fh.write(f"# Partner checklist check — {serial}\n\n| Case | Result | Detail |\n|---|---|---|\n")
        for n, r, detail in results:
            fh.write(f"| {n} | {r} | {detail} |\n")
    for n, r, detail in results:
        print(f"{r}  {n}  {detail}")
    print(run)
    sys.exit(0 if all(r == "PASS" for _, r, _ in results) else 1)


if __name__ == "__main__":
    main(*sys.argv[1:4])
