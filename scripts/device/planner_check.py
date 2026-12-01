"""Scripted check of the Life Planner on a debug build (free user).

Usage: python3 -I scripts/device/planner_check.py <adb-serial>
Needs a rootable emulator: the clock is set to 1 Dec 2026 10:00 IST and the oracle is the app's own
Room database (databases/planner.db, read with sqlite3 as root). Screen text is used to find controls
and to confirm what the user sees. Writes scripts/device/runs/<timestamp>-planner/results.md plus a
screenshot per case.
"""
import datetime
import os
import re
import sys
import time

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from ask_check import enter_birth, onboard  # noqa: E402
from ui import PKG, Device  # noqa: E402

DB = f"/data/data/{PKG}/databases/planner.db"


def sql(d, q):
    out = d.adb("shell", "sqlite3", DB, f'"{q}"', check=False).strip()
    return [row.split("|") for row in out.splitlines() if row]


def wait_rows(d, q, n, timeout=10):
    for _ in range(timeout * 2):
        rows = sql(d, q)
        if len(rows) == n:
            return rows
        time.sleep(0.5)
    raise AssertionError(f"expected {n} rows for {q!r}, got {sql(d, q)}")


def wait_loaded(d, timeout=40):
    for _ in range(timeout):
        if not d.find("Finding your windows", exact=False):
            return
        time.sleep(1)
    raise AssertionError("windows still loading")


def open_planner(d):
    d.tap("Today", wait=3, last=True)
    d.scroll_to("Life planner")
    d.tap("Life planner", wait=3)
    assert d.find("Pick what you want to do", exact=False), "planner screen not open"


def main(serial):
    d = Device(serial)
    d.adb("root", check=False)
    time.sleep(2)
    run = os.path.join(os.path.dirname(os.path.abspath(__file__)), "runs",
                       datetime.datetime.now().strftime("%Y%m%d-%H%M%S") + "-planner")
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
    onboard(d)
    d.tap("Today", wait=3, last=True)
    enter_birth(d)

    def add_marriage():
        open_planner(d)
        d.tap("Add a goal", wait=2)
        d.tap("Get married", wait=1)
        d.tap("Add", wait=3, last=True)
        goals = wait_rows(d, "SELECT kind, done FROM life_goal", 1)
        assert goals == [["MARRIAGE", "0"]], goals
        steps = wait_rows(d, "SELECT text FROM goal_step ORDER BY position", 3)
        return f"saved {goals[0][0]} with {len(steps)} default steps"
    case("Adding a goal saves it with its default checklist", add_marriage)

    def windows_shown():
        wait_loaded(d)
        texts = d.collect_all()
        tiers = [x for x in texts if x in ("Strong", "Good", "Go easy")]
        ranges = [x for x in texts if re.fullmatch(r"\d{1,2} \w{3} \d{4} – \d{1,2} \w{3} \d{4}", x)]
        assert tiers and ranges, f"no windows on screen: {texts[:40]}"
        days = [x for x in texts if re.fullmatch(r"\w{3}, \d{1,2} \w{3} \d{4}", x)]
        assert len(days) == 2, f"free user should see 2 dates, saw {days}"
        assert "See every window and date with Premium" in texts, "no unlock prompt"
        return f"{len(tiers)} windows ({', '.join(sorted(set(tiers)))}); dates shown: {', '.join(days)}"
    case("Windows render and a free user sees two dates", windows_shown)

    def tick_and_add_step():
        d.scroll_to("Before you act")
        first = sql(d, "SELECT text FROM goal_step ORDER BY position LIMIT 1")[0][0]
        boxes = [n for n in d.nodes() if n["text"] == first]
        assert boxes, f"step {first!r} not on screen"
        d.adb("shell", "input", "tap", "80", str(boxes[0]["center"][1]))
        time.sleep(2)
        assert sql(d, "SELECT done FROM goal_step ORDER BY position LIMIT 1") == [["1"]], "tick not saved"
        d.tap("Add a step", wait=1)
        d.adb("shell", "input", "text", "Book%sthe%shall")
        time.sleep(1)
        if "mInputShown=true" in d.adb("shell", "dumpsys", "input_method"):
            d.adb("shell", "input", "keyevent", "BACK")
            time.sleep(1)
        d.tap("Add", wait=2, last=True)
        rows = wait_rows(d, "SELECT text, position FROM goal_step ORDER BY position", 4)
        assert rows[-1] == ["Book the hall", "3"], rows
        return "first step ticked; 'Book the hall' saved at position 3"
    case("Checklist ticks and new steps are saved", tick_and_add_step)

    def second_goal_paywall():
        d.scroll_to("Add a goal")
        assert d.find("The free plan includes one goal", exact=False), "free-plan note missing"
        d.tap("Add a goal", wait=3)
        assert not d.find("Get married"), "dialog opened instead of the paywall"
        assert len(sql(d, "SELECT id FROM life_goal")) == 1
        d.back(wait=2)
        return "second goal opens the paywall; still 1 goal saved"
    case("A free user's second goal opens the paywall", second_goal_paywall)

    def survives_restart():
        d.adb("shell", "am", "force-stop", PKG)
        d.adb("shell", "am", "start", "-n", f"{PKG}/com.astroveda.app.MainActivity")
        d.wait_for("Your day", timeout=40)
        open_planner(d)
        wait_loaded(d)
        assert d.find("Get married"), "goal missing after restart"
        assert sql(d, "SELECT COUNT(*) FROM goal_step") == [["4"]]
        return "goal and 4 steps still there after force-stop"
    case("Goals survive an app restart", survives_restart)

    def remove_cascades():
        d.scroll_to("Remove goal")
        d.tap("Remove goal", wait=2)
        wait_rows(d, "SELECT id FROM life_goal", 0)
        assert sql(d, "SELECT COUNT(*) FROM goal_step") == [["0"]], "steps left behind"
        return "goal removed and its steps cascaded"
    case("Removing a goal removes its steps", remove_cascades)

    d.adb("shell", "settings", "put", "global", "auto_time", "1")
    with open(os.path.join(run, "results.md"), "w") as fh:
        fh.write(f"# Life Planner check — {serial}\n\n| Case | Result | Detail |\n|---|---|---|\n")
        for n, r, detail in results:
            fh.write(f"| {n} | {r} | {detail} |\n")
    for n, r, detail in results:
        print(f"{r}  {n}  {detail}")
    print(run)
    sys.exit(0 if all(r == "PASS" for _, r, _ in results) else 1)


if __name__ == "__main__":
    main(sys.argv[1])
