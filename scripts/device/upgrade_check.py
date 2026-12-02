"""Upgrade check: a signed 1.1.1 install updated in place to the signed release candidate.

Usage: engine/.venv/bin/python scripts/device/upgrade_check.py <adb-serial> <old-release.apk> <new-release.apk>
Drives the app through LoopDrive (loop.LoopDevice). Needs a rootable emulator: release builds aren't
debuggable, so app state is read as root. The emulator's network is switched off for the whole run, so a
release build sends nothing to production Firebase and Remote Config falls back to the in-code defaults
(what ships). Oracles: the birth profile in the Preferences DataStore before and after the update, the
planner Room database, WorkManager's database, and the package's versionCode.
Writes scripts/device/runs/<timestamp>-upgrade/results.md plus a screenshot per case.
"""
import datetime
import os
import re
import subprocess
import sys
import time

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
from ask_check import enter_birth, onboard  # noqa: E402
from gates_check import fill_partner  # noqa: E402
from good_for_check import _fields  # noqa: E402
from loop import LoopDevice  # noqa: E402
from planner_check import open_planner, sql, wait_loaded  # noqa: E402
from ui import PKG  # noqa: E402

PROFILE = f"/data/data/{PKG}/files/datastore/astr_profile.preferences_pb"
WORKDB = f"/data/data/{PKG}/no_backup/androidx.work.workdb"


def profile(d):
    raw = subprocess.run(["adb", "-s", d.serial, "exec-out", "cat", PROFILE], capture_output=True, check=True).stdout
    out = {}
    for entry in _fields(raw):
        key, value = _fields(entry)
        v = _fields(value)[0]
        out[key.decode()] = v.decode() if isinstance(v, bytes) else v
    return out


def version(d):
    return re.search(r"versionCode=(\d+)", d.adb("shell", "dumpsys", "package", PKG)).group(1)


def main(serial, old_apk, new_apk):
    d = LoopDevice(serial)
    d.adb("root", check=False)
    time.sleep(2)
    run = os.path.join(HERE, "runs", datetime.datetime.now().strftime("%Y%m%d-%H%M%S") + "-upgrade")
    os.makedirs(run)
    results = []

    def case(name, fn):
        try:
            results.append((name, "PASS", fn() or ""))
        except Exception as e:  # noqa: BLE001 — every failure is a case result
            results.append((name, "FAIL", f"{type(e).__name__}: {e}"))
        d.screenshot(os.path.join(run, re.sub(r"\W+", "_", name)[:60] + ".png"))

    before = {}
    try:
        d.adb("shell", "svc", "wifi", "disable")
        d.adb("shell", "svc", "data", "disable")
        d.adb("shell", "settings", "put", "global", "auto_time", "0")
        d.adb("shell", "date", "120210002026.00")
        d.adb("uninstall", PKG, check=False)
        d.adb("install", old_apk)
        assert version(d) == "6", version(d)
        onboard(d)
        d.tap("Today", wait=3, last=True)
        enter_birth(d)
        before.update(profile(d))
        d.adb("shell", "pm", "grant", PKG, "android.permission.POST_NOTIFICATIONS")
        prefs = f"/data/data/{PKG}/shared_prefs/reminder.xml"
        d.adb("shell", "am", "force-stop", PKG)
        d.adb("shell", f"sed -i 's/name=\"enabled\" value=\"false\"/name=\"enabled\" value=\"true\"/' {prefs}")
        assert 'name="enabled" value="true"' in d.adb("shell", "cat", prefs), d.adb("shell", "cat", prefs)
        d.adb("shell", "am", "start", "-n", f"{PKG}/com.astroveda.app.MainActivity")
        d.wait_for("Your day", timeout=60)
        old_jobs = d.adb("shell", "sqlite3", WORKDB, '"SELECT worker_class_name, state FROM workspec WHERE interval_duration > 0"')
        assert "DailyHoroscopeWorker|0" in old_jobs, f"1.1.1 precondition: reminder not scheduled: {old_jobs}"

        def update_keeps_profile():
            d.adb("install", "-r", new_apk)
            assert version(d) == "7", version(d)
            d.adb("shell", "am", "start", "-n", f"{PKG}/com.astroveda.app.MainActivity")
            d.wait_for("Your day", timeout=60)
            after = profile(d)
            assert after == before, f"profile changed: {before} -> {after}"
            return f"versionCode 6 → 7; birth profile identical ({before['day']}/{before['month']}/{before['year']} {before['hour']}:{before['minute']:02d})"
        case("Updating 1.1.1 to 1.2.0 keeps the saved chart", update_keeps_profile)

        def today_and_ask():
            d.scroll_to("Good day to start")
            nav = {n["text"] for n in d.nodes()}
            assert "Ask" not in nav, "Ask tab visible with ask_enabled defaulting to off"
            return "Good-for card shows; no Ask tab"
        case("Today shows the Good-for card and Ask stays hidden", today_and_ask)

        def planner_in_release():
            open_planner(d)
            d.tap("Add a goal", wait=2)
            d.tap("Get married", wait=1)
            d.tap("Add", wait=3, last=True)
            wait_loaded(d, timeout=90)
            assert sql(d, "SELECT kind FROM life_goal") == [["MARRIAGE"]]
            assert sql(d, "PRAGMA user_version") == [["2"]]
            texts = d.collect_all()
            assert any(t in ("Strong", "Good", "Go easy") for t in texts), "no windows rendered"
            d.back(wait=2)
            return "goal saved in planner.db v2 and windows rendered in the minified build"
        case("The Life Planner works in the release build", planner_in_release)

        def weekly_job():
            d_rows = subprocess.run(["adb", "-s", serial, "shell", "sqlite3", WORKDB,
                                     '"SELECT worker_class_name, state FROM workspec WHERE interval_duration > 0"'],
                                    capture_output=True, text=True).stdout
            assert "ChartEventsWorker|0" in d_rows, d_rows
            return d_rows.strip().replace("\n", "; ")
        case("The weekly timing alert is scheduled after the update", weekly_job)

        def porutham_in_release():
            d.tap("Match", wait=3, last=True)
            fill_partner(d, "03141994", bride=False)
            fill_partner(d, "11021996", bride=True)
            d.scroll_to("Check Compatibility")
            d.tap("Check Compatibility", wait=4)
            d.scroll_to("Tamil porutham (10)")
            d.swipe(up=True)
            texts = [n["text"] for n in d.nodes() if n["text"]]
            assert any(t.endswith(" of 10 match") for t in texts) and "Rajju" in texts, texts
            return next(t for t in texts if t.endswith(" of 10 match"))
        case("Porutham renders in the release build", porutham_in_release)
    finally:
        d.adb("shell", "svc", "wifi", "enable")
        d.adb("shell", "svc", "data", "enable")
        d.adb("shell", "settings", "put", "global", "auto_time", "1")
        d.close()

    with open(os.path.join(run, "results.md"), "w") as fh:
        fh.write(f"# Upgrade check 1.1.1 → 1.2.0 (LoopDrive) — {serial}\n\n| Case | Result | Detail |\n|---|---|---|\n")
        for n, r, detail in results:
            fh.write(f"| {n} | {r} | {detail} |\n")
    for n, r, detail in results:
        print(f"{r}  {n}  {detail}")
    print(run)
    sys.exit(0 if all(r == "PASS" for _, r, _ in results) else 1)


if __name__ == "__main__":
    main(*sys.argv[1:4])
