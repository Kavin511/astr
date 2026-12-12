"""Weekly JeeveAstro metrics: collect, snapshot to data/<week-end>.json, render reports/<week-end>.md."""
import argparse
import json
import os
import sys
from datetime import date, datetime, timedelta, timezone
from pathlib import Path
from typing import Optional

sys.path.insert(0, str(Path(__file__).resolve().parent))
import ga4  # noqa: E402
import play_reports  # noqa: E402
import play_reviews  # noqa: E402

ROOT = Path(__file__).resolve().parent.parent
IST = timezone(timedelta(hours=5, minutes=30))


def last_full_week(today: date):
    end = today - timedelta(days=today.weekday() + 1)
    return end - timedelta(days=6), end


def collect(start: date, end: date, fixtures: Optional[str]) -> dict:
    pkg = os.environ.get("PLAY_PACKAGE", "com.devstudioworks.pushya")
    snap: dict = {"week_start": start.isoformat(), "week_end": end.isoformat(), "errors": {}}

    try:
        if fixtures:
            fetch, lister = play_reports.dir_source(fixtures)
        elif os.environ.get("PLAY_BUCKET"):
            fetch, lister = play_reports.gcs_source(os.environ["PLAY_BUCKET"])
        else:
            fetch = None
        if fetch:
            snap["play"] = play_reports.collect(fetch, lister, pkg, start, end)
        else:
            snap["errors"]["play"] = "PLAY_BUCKET not set"
    except Exception as e:  # each source fails on its own so the rest of the report still goes out
        snap["errors"]["play"] = f"{type(e).__name__}: {e}"

    if fixtures:
        p = Path(fixtures, "reviews.json")
        snap["reviews"] = json.loads(p.read_text()) if p.exists() else []
    else:
        try:
            snap["reviews"] = play_reviews.collect(pkg)
        except Exception as e:
            snap["errors"]["reviews"] = f"{type(e).__name__}: {e}"

    if fixtures:
        p = Path(fixtures, "ga4.json")
        if p.exists():
            snap["ga4"] = json.loads(p.read_text())
    elif os.environ.get("GA4_PROPERTY_ID"):
        try:
            snap["ga4"] = ga4.collect(os.environ["GA4_PROPERTY_ID"], start, end, os.environ.get("GA4_STREAM_ID", ""))
        except Exception as e:
            snap["errors"]["ga4"] = f"{type(e).__name__}: {e}"
    else:
        snap["errors"]["ga4"] = "GA4_PROPERTY_ID not set"
    return snap


def previous(data_dir: Path, end: str) -> dict:
    older = sorted(p for p in data_dir.glob("*.json") if p.stem < end)
    return json.loads(older[-1].read_text()) if older else {}


def get(d: dict, path: str):
    for k in path.split("."):
        if not isinstance(d, dict) or k not in d:
            return None
        d = d[k]
    return d


def fmt(v, pct=False) -> str:
    if v is None:
        return "–"
    if pct:
        return f"{v:.1f}%"
    return f"{v:,.2f}" if isinstance(v, float) and not v.is_integer() else f"{int(v):,}"


def change(cur, prev, pct=False) -> str:
    if cur is None or prev is None:
        return ""
    if pct:
        return f"{cur - prev:+.1f} pts"
    if prev == 0:
        return "new" if cur else "0"
    d = (cur - prev) / prev * 100
    return "0%" if round(d) == 0 else f"{d:+.0f}%"


def rate(a, b):
    return a / b * 100 if a is not None and b else None


def render(cur: dict, prev: dict) -> str:
    L = [f"# JeeveAstro weekly — {cur['week_start']} to {cur['week_end']}", ""]

    def row(label, path=None, val=None, pval=None, pct=False):
        c = get(cur, path) if path else val
        p = get(prev, path) if path else pval
        if c is None and p is None:
            return
        L.append(f"| {label} | {fmt(c, pct)} | {fmt(p, pct)} | {change(c, p, pct)} |")

    L += ["## Play Store", "", "| Metric | This week | Last week | Change |", "|---|---|---|---|"]
    row("New installs (users)", "play.installs.user_installs")
    row("Uninstalls (users)", "play.installs.user_uninstalls")
    row("Active devices", "play.installs.active_devices")
    row("Average rating", "play.rating.total_average")
    acq_c, acq_p = get(cur, "play.acquisition") or {}, get(prev, "play.acquisition") or {}
    for ch in sorted(set(acq_c) | set(acq_p)):
        c, p = acq_c.get(ch, {}), acq_p.get(ch, {})
        row(f"{ch}: listing visitors", val=c.get("visitors"), pval=p.get("visitors"))
        row(f"{ch}: visitor → install", val=rate(c.get("installers"), c.get("visitors")),
            pval=rate(p.get("installers"), p.get("visitors")), pct=True)
    row("New subscriptions", "play.subscriptions.new")
    row("Cancelled subscriptions", "play.subscriptions.cancelled")
    row("Active subscriptions", "play.subscriptions.active")
    days = get(cur, "play.installs.days")
    if days is not None and days < 7:
        L.append(f"\nPlay data covers {days} of 7 days (last day {get(cur, 'play.installs.last_day')}); Play publishes with a lag.")

    if "ga4" in cur:
        L += ["", "## In-app funnel (users who allowed analytics)", "",
              "| Step | Users this week | Last week | Change |", "|---|---|---|---|"]
        row("Active users", "ga4.active_users")
        row("New users", "ga4.new_users")
        for ev in ga4.FUNNEL:
            row(ev, f"ga4.events.{ev}.users")
        new = get(cur, "ga4.new_users")
        row("Onboarding done ÷ new users", val=rate(get(cur, "ga4.events.onboarding_complete.users"), new),
            pval=rate(get(prev, "ga4.events.onboarding_complete.users"), get(prev, "ga4.new_users")), pct=True)
        row("Purchase attempts ÷ paywall viewers", val=rate(get(cur, "ga4.events.purchase_result.users"),
            get(cur, "ga4.events.paywall_view.users")), pval=rate(get(prev, "ga4.events.purchase_result.users"),
            get(prev, "ga4.events.paywall_view.users")), pct=True)

    revs = cur.get("reviews")
    if revs is not None:
        L += ["", f"## Reviews this week ({len(revs)})", ""]
        for r in sorted(revs, key=lambda r: r.get("stars") or 0):
            text = (r.get("text") or "").replace("\n", " ")
            L.append(f"- {'★' * (r.get('stars') or 0)} {text[:300]}{'' if r.get('replied') else '  _(no reply yet)_'}")
        if not revs:
            L.append("No new reviews.")

    if cur.get("errors"):
        L += ["", "## Not collected", ""] + [f"- {k}: {v}" for k, v in cur["errors"].items()]
    return "\n".join(L) + "\n"


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--week-end", help="YYYY-MM-DD (a Sunday); default: last full week in IST")
    ap.add_argument("--fixtures", help="read sample data from this folder instead of Google")
    ap.add_argument("--out", default=str(ROOT), help="folder holding data/ and reports/")
    a = ap.parse_args()

    if a.week_end:
        end = date.fromisoformat(a.week_end)
        start = end - timedelta(days=6)
    else:
        start, end = last_full_week(datetime.now(IST).date())

    out = Path(a.out)
    (out / "data").mkdir(parents=True, exist_ok=True)
    (out / "reports").mkdir(parents=True, exist_ok=True)
    snap = collect(start, end, a.fixtures)
    prev = previous(out / "data", end.isoformat())
    (out / "data" / f"{end}.json").write_text(json.dumps(snap, indent=2, ensure_ascii=False) + "\n")
    report = out / "reports" / f"{end}.md"
    report.write_text(render(snap, prev))
    print(report)


if __name__ == "__main__":
    main()
