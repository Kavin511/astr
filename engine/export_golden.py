"""Export golden test vectors from the validated Python reference engine.

These JSON files are the ground truth for the on-device Kotlin port: the Kotlin
engine must reproduce them (longitudes within tolerance, discrete fields exact).
This lets the port be validated automatically against the reference, with no
dependency on AstroSage for the port step itself.

Run:
    .venv/bin/python export_golden.py
Writes:
    golden/charts.json    full chart per birth
    golden/matches.json   full Guna Milan per pair
"""

import json
from pathlib import Path

from kundli import (BirthInput, chart_to_dict, compute_chart, compute_match,
                    match_to_dict)

# Diverse births: eras, hemispheres of the day, historical tz, a southern city.
CHART_BIRTHS = [
    BirthInput(1990, 1, 1, 12, 0, 0, "Asia/Kolkata", 28.6139, 77.2090, "Delhi midday 1990"),
    BirthInput(1985, 7, 15, 3, 30, 0, "Asia/Kolkata", 19.0760, 72.8777, "Mumbai predawn 1985"),
    BirthInput(2000, 11, 20, 18, 45, 0, "Asia/Kolkata", 13.0827, 80.2707, "Chennai evening 2000"),
    BirthInput(1940, 3, 10, 9, 15, 0, "Asia/Kolkata", 22.5726, 88.3639, "Kolkata 1940 (hist tz)"),
    BirthInput(1975, 8, 30, 23, 55, 0, "Asia/Kolkata", 26.9124, 75.7873, "Jaipur near-midnight 1975"),
    BirthInput(2010, 2, 14, 6, 5, 0, "Asia/Kolkata", 17.3850, 78.4867, "Hyderabad dawn 2010"),
]

MATCH_PAIRS = [
    (BirthInput(1990, 1, 1, 12, 0, 0, "Asia/Kolkata", 28.6139, 77.2090, "Groom 1"),
     BirthInput(1992, 6, 15, 9, 30, 0, "Asia/Kolkata", 19.0760, 72.8777, "Bride 1")),
    (BirthInput(1988, 3, 22, 20, 10, 0, "Asia/Kolkata", 13.0827, 80.2707, "Groom 2"),
     BirthInput(1991, 11, 5, 6, 45, 0, "Asia/Kolkata", 22.5726, 88.3639, "Bride 2")),
    (BirthInput(1983, 9, 9, 14, 20, 0, "Asia/Kolkata", 26.9124, 75.7873, "Groom 3"),
     BirthInput(1986, 12, 25, 4, 5, 0, "Asia/Kolkata", 17.3850, 78.4867, "Bride 3")),
]


def main() -> None:
    out = Path(__file__).parent / "golden"
    out.mkdir(exist_ok=True)

    charts = [chart_to_dict(compute_chart(b)) for b in CHART_BIRTHS]
    (out / "charts.json").write_text(json.dumps(charts, indent=2))

    matches = []
    for groom, bride in MATCH_PAIRS:
        gc, bc = compute_chart(groom), compute_chart(bride)
        gm = next(p for p in gc.planets if p.name == "Moon")
        bm = next(p for p in bc.planets if p.name == "Moon")
        g_mars = next(p for p in gc.planets if p.name == "Mars").house
        b_mars = next(p for p in bc.planets if p.name == "Mars").house
        matches.append({
            "groom": groom.name,
            "bride": bride.name,
            # Inputs the koota logic consumes — lets the Kotlin matchmaking port
            # be tested without wiring an ephemeris.
            "groom_moon": {"sign_index": gm.sign_index, "nakshatra_index": gm.nakshatra_index},
            "bride_moon": {"sign_index": bm.sign_index, "nakshatra_index": bm.nakshatra_index},
            "groom_mars_house": g_mars,
            "bride_mars_house": b_mars,
            "result": match_to_dict(compute_match(groom, bride)),
        })
    (out / "matches.json").write_text(json.dumps(matches, indent=2))

    print(f"Wrote {len(charts)} charts and {len(matches)} matches to {out}/")


if __name__ == "__main__":
    main()
