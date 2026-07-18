"""CLI: cast a kundli and print it as a readable table + JSON.

Usage:
    .venv/bin/python cast.py            # runs the built-in demo birth
    .venv/bin/python cast.py --json     # JSON only (for piping)
"""

import json
import sys

from kundli import BirthInput, chart_to_dict, compute_chart

# Demo birth — replace with real data or wire up args as needed.
DEMO = BirthInput(
    year=1990, month=1, day=1, hour=12, minute=0, second=0,
    tz="Asia/Kolkata", lat=28.6139, lon=77.2090, name="Demo (New Delhi)",
)


def print_table(chart) -> None:
    d = chart_to_dict(chart)
    print(f"Name : {d['input']['name']}")
    print(f"Born : {d['input']['date']} {d['input']['time']} {d['input']['tz']}")
    print(f"Place: lat {d['input']['lat']}, lon {d['input']['lon']}")
    print(f"JD-UT: {d['julian_day_ut']}   Ayanamsa: {d['ayanamsa']}   "
          f"Ephemeris: {d['ephemeris']}")
    print()
    a = d["ascendant"]
    print(f"Lagna: {a['sign']} ({a['sign_en']}) {a['degrees_in_sign']:.4f}°  "
          f"{a['nakshatra']} pada {a['pada']}")
    print()
    hdr = f"{'Graha':<9}{'Sign':<12}{'Deg':>9}  {'House':>5}  " \
          f"{'Nakshatra':<18}{'Pada':>4}  {'Lord':<8}{'R':>2}"
    print(hdr)
    print("-" * len(hdr))
    for p in d["planets"]:
        print(f"{p['name']:<9}{p['sign']:<12}{p['degrees_in_sign']:>9.4f}  "
              f"{p['house']:>5}  {p['nakshatra']:<18}{p['pada']:>4}  "
              f"{p['nakshatra_lord']:<8}{'R' if p['retrograde'] else '':>2}")


def main() -> None:
    chart = compute_chart(DEMO)
    if "--json" in sys.argv:
        print(json.dumps(chart_to_dict(chart), indent=2))
    else:
        print_table(chart)


if __name__ == "__main__":
    main()
