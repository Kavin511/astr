"""CLI: compute the Vimshottari Dasha timeline for a birth and print it.

Usage:
    .venv/bin/python dasha_demo.py            # readable table for the demo birth
    .venv/bin/python dasha_demo.py --json     # JSON only (for piping)
"""

import json
import sys
from datetime import datetime, timezone

from kundli import BirthInput, compute_chart, compute_dasha, dasha_to_dict

# Demo birth — same as cast.py's demo.
DEMO = BirthInput(
    year=1990, month=1, day=1, hour=12, minute=0, second=0,
    tz="Asia/Kolkata", lat=28.6139, lon=77.2090, name="Demo (New Delhi)",
)

# Fixed "now" for the current-dasha lookup.
NOW = datetime(2026, 7, 18, 0, 0, 0, tzinfo=timezone.utc)


def print_table(dasha) -> None:
    d = dasha_to_dict(dasha)
    print(f"Moon longitude : {d['moon_longitude']:.4f}°  "
          f"({d['birth_nakshatra']}, index {d['birth_nakshatra_index']})")
    print(f"Starting lord  : {d['starting_lord']}  "
          f"balance {d['balance_years']:.4f}y  "
          f"(elapsed {d['fraction_elapsed'] * 100:.2f}% of nakshatra)")
    print()
    hdr = f"{'#':>2}  {'Lord':<9}{'Years':>10}  {'Start':<26}{'End':<26}"
    print(hdr)
    print("-" * len(hdr))
    for i, m in enumerate(d["maha_dashas"]):
        print(f"{i:>2}  {m['lord']:<9}{m['years']:>10.4f}  "
              f"{m['start_date']:<26}{m['end_date']:<26}")
    if d["current"]:
        cur = d["current"]["maha"]
        print()
        print(f"Current Maha Dasha at {NOW.date()}: {cur['lord']}")
        print("  Antar Dashas:")
        for a in d["current"]["antar_dashas"]:
            print(f"    {a['lord']:<9}{a['years']:>9.4f}y  "
                  f"{a['start_date']} -> {a['end_date']}")


def main() -> None:
    chart = compute_chart(DEMO)
    dasha = compute_dasha(chart, now=NOW)
    if "--json" in sys.argv:
        print(json.dumps(dasha_to_dict(dasha), indent=2))
    else:
        print_table(dasha)


if __name__ == "__main__":
    main()
