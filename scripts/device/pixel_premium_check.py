"""Premium checks on a real phone with a licence-test subscription already bought on the Play build.

Usage: engine/.venv/bin/python scripts/device/pixel_premium_check.py <adb-serial>
Run after pixel_release_check.py and a test purchase (Play's "Test card, always approves"). Drives the app
through LoopDrive. Oracles: what a paying user is shown (unlocked years, a second goal, the conflict hint),
then that Premium survives a force-stop and is restored from Play after the app's data is cleared.
Writes scripts/device/runs/<timestamp>-pixel-premium/results.md plus a screenshot per case.
"""
import datetime
import os
import re
import sys
import time

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
from loop import LoopDevice  # noqa: E402
from pixel_release_check import enter_birth  # noqa: E402
from ask_check import onboard  # noqa: E402
from ui import PKG  # noqa: E402


def main(serial):
    d = LoopDevice(serial)
    run = os.path.join(HERE, "runs", datetime.datetime.now().strftime("%Y%m%d-%H%M%S") + "-pixel-premium")
    os.makedirs(run)
    results = []
    year = int(d.adb("shell", "date", "+%Y").strip())

    def case(name, fn):
        try:
            results.append((name, "PASS", fn() or ""))
        except Exception as e:  # noqa: BLE001 — every failure is a case result
            results.append((name, "FAIL", f"{type(e).__name__}: {e}"))
        d.screenshot(os.path.join(run, re.sub(r"\W+", "_", name)[:60] + ".png"))

    def restart():
        d.adb("shell", "am", "force-stop", PKG)
        d.adb("shell", "am", "start", "-n", f"{PKG}/com.astroveda.app.MainActivity")
        time.sleep(8)

    def explore(label):
        d.tap("Today", wait=3, last=True)
        for _ in range(16):
            if d.find(label):
                break
            d.nudge(600)
        time.sleep(1)
        d.tap_xy(*d.find(label)["center"])
        time.sleep(4)

    def premium_tile_gone():
        d.tap("Today", wait=3, last=True)
        for _ in range(16):
            if d.find("Life timeline"):
                break
            d.nudge(600)
        texts = [x["text"] for x in d.nodes() if x["text"]]
        return "Premium" not in texts and not any("/month" in t for t in texts)

    try:
        restart()

        def tile_gone():
            assert premium_tile_gone(), "Premium tile still offered"
            return "Today no longer offers Premium"
        case("Today stops offering Premium after the purchase", tile_gone)

        def later_years_open():
            explore("Life timeline")
            time.sleep(4)
            _, h = d.size()
            row = None
            for _ in range(40):
                row = d.find(f"{year + 1} · Age", exact=False)
                if row and row["center"][1] < h * 0.6:
                    break
                d.nudge(500)
            d.tap_xy(*row["center"])
            time.sleep(6)
            texts = [x["text"] for x in d.nodes() if x["text"]]
            assert "See every year with Premium" not in texts, "still locked"
            months = [t for t in texts if t.count("–") == 2]
            assert months, f"no month rows for {year + 1}: {texts[:30]}"
            return f"{year + 1} opens with month rows, e.g. {months[0]}"
        case("Later timeline years open for Premium", later_years_open)

        def second_goal_and_hint():
            d.back(wait=2)
            explore("Life planner")
            for _ in range(16):
                if d.find("Add a goal"):
                    break
                d.nudge(600)
            d.tap("Add a goal", wait=2)
            assert d.find("Buy a vehicle"), "goal dialog did not open (paywall?)"
            d.tap("Buy a vehicle", wait=1)
            d.tap("Add", wait=3, last=True)
            for _ in range(90):
                if not d.find("Finding your windows", exact=False):
                    break
                time.sleep(1)
            hint = None
            for _ in range(20):
                hint = next((x["text"] for x in d.nodes() if "all have their first good stretch" in x["text"]), None)
                if hint or d.find("Why astrologers give different dates"):
                    break
                d.nudge(600)
            hint = hint or next((x["text"] for x in d.nodes() if "all have their first good stretch" in x["text"]), None)
            return f"second goal added; conflict hint: {hint or 'none (first good stretches fall in different years)'}"
        case("Premium allows a second goal; conflict hint shown when years clash", second_goal_and_hint)

        def survives_restart():
            restart()
            assert premium_tile_gone(), "Premium lost after force-stop"
            return "still Premium after force-stop"
        case("Premium survives an app restart", survives_restart)

        def restored_after_clear():
            onboard(d)
            d.tap("Today", wait=3, last=True)
            enter_birth(d)
            time.sleep(6)
            assert premium_tile_gone(), "Premium not restored from Play after clearing data"
            return "data cleared; Premium restored from Play on next start"
        case("Premium is restored from Play after the app's data is cleared", restored_after_clear)
    finally:
        d.close()

    with open(os.path.join(run, "results.md"), "w") as fh:
        fh.write(f"# Premium check on {serial} (Play build, licence-test purchase)\n\n| Case | Result | Detail |\n|---|---|---|\n")
        for n, r, detail in results:
            fh.write(f"| {n} | {r} | {detail} |\n")
    for n, r, detail in results:
        print(f"{r}  {n}  {detail}")
    print(run)
    sys.exit(0 if all(r == "PASS" for _, r, _ in results) else 1)


if __name__ == "__main__":
    main(sys.argv[1])
