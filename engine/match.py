"""CLI: run Guna Milan matchmaking between two births.

Usage:
    .venv/bin/python match.py            # readable report for the demo pair
    .venv/bin/python match.py --json     # JSON only
"""

import json
import sys

from kundli import BirthInput, compute_match, match_to_dict

GROOM = BirthInput(
    year=1990, month=1, day=1, hour=12, minute=0, second=0,
    tz="Asia/Kolkata", lat=28.6139, lon=77.2090, name="Groom (demo)",
)
BRIDE = BirthInput(
    year=1992, month=6, day=15, hour=9, minute=30, second=0,
    tz="Asia/Kolkata", lat=19.0760, lon=72.8777, name="Bride (demo)",
)


def print_report(m) -> None:
    print(f"Guna Milan: {GROOM.name}  x  {BRIDE.name}")
    print("=" * 60)
    hdr = f"{'Koota':<14}{'Score':>7} / {'Max':<4}  Detail"
    print(hdr)
    print("-" * 60)
    for k in m.kootas:
        print(f"{k.name:<14}{k.score:>7.1f} / {k.max:<4.0f}  {k.detail}")
    print("-" * 60)
    print(f"{'TOTAL':<14}{m.total:>7.1f} / {m.maximum:<4.0f}  {m.verdict}")
    print()
    print("Mangal Dosha (Manglik):")
    print(f"  Groom: {'Yes' if m.mangal.groom_manglik else 'No'} "
          f"(Mars in house {m.mangal.groom_mars_house})")
    print(f"  Bride: {'Yes' if m.mangal.bride_manglik else 'No'} "
          f"(Mars in house {m.mangal.bride_mars_house})")
    print(f"  -> {m.mangal.verdict}")


def main() -> None:
    m = compute_match(GROOM, BRIDE)
    if "--json" in sys.argv:
        print(json.dumps(match_to_dict(m), indent=2))
    else:
        print_report(m)


if __name__ == "__main__":
    main()
