"""Export Vimshottari Dasha golden vectors from the Python reference engine.

Ground truth for the on-device Kotlin dasha port: the Kotlin engine must
reproduce these Maha Dasha timelines (lords + order exact, dates/years within a
small tolerance) and the birth balance.

The dasha depends only on the Moon's longitude + the birth instant, so we export
those inputs alongside the full result — letting the Kotlin port be tested with
no ephemeris (same pattern as export_golden.py's match vectors).

Run:
    .venv/bin/python export_dasha_golden.py
Writes:
    golden/dasha.json
"""

import json
from datetime import datetime, timezone
from pathlib import Path

from kundli import BirthInput, compute_chart, compute_dasha, dasha_to_dict

# Reuse the diverse births from export_golden.py.
DASHA_BIRTHS = [
    BirthInput(1990, 1, 1, 12, 0, 0, "Asia/Kolkata", 28.6139, 77.2090, "Delhi midday 1990"),
    BirthInput(1985, 7, 15, 3, 30, 0, "Asia/Kolkata", 19.0760, 72.8777, "Mumbai predawn 1985"),
    BirthInput(2000, 11, 20, 18, 45, 0, "Asia/Kolkata", 13.0827, 80.2707, "Chennai evening 2000"),
    BirthInput(1940, 3, 10, 9, 15, 0, "Asia/Kolkata", 22.5726, 88.3639, "Kolkata 1940 (hist tz)"),
    BirthInput(1975, 8, 30, 23, 55, 0, "Asia/Kolkata", 26.9124, 75.7873, "Jaipur near-midnight 1975"),
    BirthInput(2010, 2, 14, 6, 5, 0, "Asia/Kolkata", 17.3850, 78.4867, "Hyderabad dawn 2010"),
    BirthInput(2024, 2, 25, 8, 0, 0, "Asia/Kolkata", 18.5204, 73.8567, "Pune 2024, still in the birth maha"),
]

# Fixed reference "now" so the current-dasha output is deterministic. Matches the
# fixed date the Kotlin test passes in (never Date.now()).
NOW = datetime(2026, 7, 18, 0, 0, 0, tzinfo=timezone.utc)


def main() -> None:
    out = Path(__file__).parent / "golden"
    out.mkdir(exist_ok=True)

    entries = []
    for b in DASHA_BIRTHS:
        chart = compute_chart(b)
        moon = next(p for p in chart.planets if p.name == "Moon")
        dasha = compute_dasha(chart, now=NOW)
        entries.append({
            "name": b.name,
            # Inputs the dasha logic consumes — lets the Kotlin port be tested
            # without an ephemeris.
            "moon_longitude": moon.longitude,
            "birth_julian_day_ut": chart.julian_day_ut,
            "now": NOW.isoformat(),
            "result": dasha_to_dict(dasha),
        })

    (out / "dasha.json").write_text(json.dumps(entries, indent=2))
    print(f"Wrote {len(entries)} dasha timelines to {out}/dasha.json")

    # Quick sanity summary.
    for e in entries:
        r = e["result"]
        first = r["maha_dashas"][0]
        cur = r["current"]["maha"]["lord"] if r["current"] else "n/a"
        print(f"  {e['name']:<28} moon={e['moon_longitude']:8.3f} "
              f"start={r['starting_lord']:<8} bal={r['balance_years']:7.3f}y "
              f"maha[{len(r['maha_dashas'])}] current={cur}")


if __name__ == "__main__":
    main()
