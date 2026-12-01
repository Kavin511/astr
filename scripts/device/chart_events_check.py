"""Scripted check of the weekly timing alert (ChartEventsWorker).

Usage: python3 -I scripts/device/chart_events_check.py <adb-serial>
Needs a debug build on a rootable emulator. Onboards a made-up profile with the clock at 20 Jan 2027 10:00 IST,
adds a "Get married" goal, then runs the real worker once through the debug-only RunChartEventsReceiver. Oracles are app
state: WorkManager's database (workspec / SystemIdInfo), the alert's shared_prefs, and the posted
notification from dumpsys. Writes scripts/device/runs/<timestamp>-chartevents/results.md.
"""
import datetime
import os
import re
import sys
import time

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from ask_check import enter_birth, onboard  # noqa: E402
from planner_check import open_planner, wait_loaded  # noqa: E402
from ui import PKG, Device  # noqa: E402

WORKDB = f"/data/data/{PKG}/no_backup/androidx.work.workdb"
PREFS = f"/data/data/{PKG}/shared_prefs/chart_events.xml"
WORKER = "com.astroveda.app.notif.ChartEventsWorker"
TODAY = datetime.date(2027, 1, 20)


def sql(d, db, q):
    return [r.split("|") for r in d.adb("shell", "sqlite3", db, f'"{q}"', check=False).strip().splitlines() if r]


def job_state(d):
    rows = sql(d, WORKDB, f"SELECT state FROM workspec WHERE worker_class_name='{WORKER}' AND interval_duration > 0 ORDER BY last_enqueue_time DESC LIMIT 1")
    return int(rows[0][0]) if rows else None


def run_job(d):
    """Runs the real ChartEventsWorker once through the debug-only RunChartEventsReceiver."""
    d.adb("shell", "am", "broadcast", "-n", f"{PKG}/com.astroveda.app.debug.RunChartEventsReceiver")
    time.sleep(20)


def our_notification(d):
    dump = d.adb("shell", "dumpsys", "notification", "--noredact")
    blocks = [b for b in dump.split("NotificationRecord(") if f"pkg={PKG}" in b and "id=1002" in b]
    if not blocks:
        return None
    title = re.search(r"android\.title=String \((.*?)\)\n", blocks[0])
    text = re.search(r"android\.text=String \((.*?)\)\n", blocks[0])
    return (title.group(1) if title else "", text.group(1) if text else "")


def last_posted(d):
    m = re.search(r'name="last_posted_epoch_day" value="(-?\d+)"', d.adb("shell", "cat", PREFS, check=False))
    return int(m.group(1)) if m else None


def main(serial):
    d = Device(serial)
    d.adb("root", check=False)
    time.sleep(2)
    run = os.path.join(os.path.dirname(os.path.abspath(__file__)), "runs",
                       datetime.datetime.now().strftime("%Y%m%d-%H%M%S") + "-chartevents")
    os.makedirs(run)
    results = []

    def case(name, fn):
        try:
            results.append((name, "PASS", fn() or ""))
        except Exception as e:  # noqa: BLE001 — every failure is a case result
            results.append((name, "FAIL", f"{type(e).__name__}: {e}"))
        d.screenshot(os.path.join(run, re.sub(r"\W+", "_", name)[:60] + ".png"))

    d.adb("shell", "settings", "put", "global", "auto_time", "0")
    d.adb("shell", "date", TODAY.strftime("%m%d1000%Y.00"))
    onboard(d)
    d.adb("shell", "pm", "grant", PKG, "android.permission.POST_NOTIFICATIONS")
    d.tap("Today", wait=3, last=True)
    enter_birth(d)
    open_planner(d)
    d.tap("Add a goal", wait=2)
    d.tap("Get married", wait=1)
    d.tap("Add", wait=3, last=True)
    wait_loaded(d)

    def scheduled():
        state = job_state(d)
        assert state == 0, f"ChartEventsWorker state {state}, expected ENQUEUED (0)"
        return "weekly job enqueued while reminders are on"
    case("The weekly job is scheduled with reminders on", scheduled)

    def posts_once():
        run_job(d)
        n = our_notification(d)
        assert n, "no timing alert posted"
        title, text = n
        assert "Get married" in title, title
        m = re.search(r"on (\w{3}, \d{1,2} \w{3})", text)
        assert m, text
        when = datetime.datetime.strptime(f"{m.group(1)} {TODAY.year}", "%a, %d %b %Y").date()
        assert TODAY < when <= TODAY + datetime.timedelta(days=7), f"window date {when} not within the week"
        assert last_posted(d) == TODAY.toordinal() - datetime.date(1970, 1, 1).toordinal(), "last-posted day not saved"
        return f"{title} / {text}"
    case("It posts the goal window opening this week", posts_once)

    def quiet_same_week():
        d.adb("shell", "cmd", "notification", "cancel_all", PKG, check=False)
        d.adb("shell", "service", "call", "notification", "1", check=False)
        before = last_posted(d)
        run_job(d)
        assert our_notification(d) is None, "posted twice in one week"
        assert last_posted(d) == before
        return "second run in the same week posts nothing"
    case("At most one alert a week", quiet_same_week)

    def off_cancels():
        d.back(wait=2)
        for _ in range(8):
            if d.find("Profile"):
                break
            d.swipe(up=False)
        d.tap("Profile", wait=3)
        d.scroll_to("Settings")
        d.tap("Settings", wait=3)
        d.scroll_to("Daily reminder")
        row = d.find("Daily reminder")
        w, _ = d.size()
        d.adb("shell", "input", "tap", str(w - 110), str(row["center"][1]))
        time.sleep(3)
        state = job_state(d)
        assert state == 5, f"ChartEventsWorker state {state}, expected CANCELLED (5)"
        return "turning the daily reminder off cancels the weekly job"
    case("Reminders off cancels the alerts", off_cancels)

    d.adb("shell", "settings", "put", "global", "auto_time", "1")
    with open(os.path.join(run, "results.md"), "w") as fh:
        fh.write(f"# Timing alert check — {serial}\n\n| Case | Result | Detail |\n|---|---|---|\n")
        for n, r, detail in results:
            fh.write(f"| {n} | {r} | {detail} |\n")
    for n, r, detail in results:
        print(f"{r}  {n}  {detail}")
    print(run)
    sys.exit(0 if all(r == "PASS" for _, r, _ in results) else 1)


if __name__ == "__main__":
    main(sys.argv[1])
