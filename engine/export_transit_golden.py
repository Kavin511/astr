"""Export transit/Sade Sati golden vectors from the Python reference.

Ground truth for the on-device Kotlin Transits port: the Kotlin engine must
reproduce these values for every (natal_moon_sign_index, transit_longitudes)
combination.

Vectors cover:
  - All 12 natal Moon sign indices
  - Saturn in each of the 12 signs relative to each natal Moon (= 12*12 combos)
  - Jupiter added to a representative subset
  - Edge cases: exact sign boundaries, both planets present, empty map

Run:
    .venv/bin/python export_transit_golden.py
Writes:
    engine/golden/transits.json
    astrocore/src/test/resources/golden/transits.json
"""

import json
from pathlib import Path

from kundli.transits import report, report_to_dict

# ---------------------------------------------------------------------------
# Build test cases
# ---------------------------------------------------------------------------

SIGNS_EN = [
    "Aries", "Taurus", "Gemini", "Cancer", "Leo", "Virgo",
    "Libra", "Scorpio", "Sagittarius", "Capricorn", "Aquarius", "Pisces",
]

# Expected Sade Sati phases for a given Saturn house-from-Moon
_EXPECTED_PHASE = {12: "RISING", 1: "PEAK", 2: "SETTING"}


def _mid_sign_lon(sign_index: int) -> float:
    """Longitude at the middle of a sign (15° in)."""
    return sign_index * 30.0 + 15.0


def _boundary_lon(sign_index: int) -> float:
    """Longitude at the exact start of a sign."""
    return float(sign_index * 30)


def _near_boundary_lon(sign_index: int) -> float:
    """Longitude just before the next sign boundary."""
    return sign_index * 30.0 + 29.999


def main() -> None:
    engine_golden = Path(__file__).parent / "golden"
    engine_golden.mkdir(exist_ok=True)

    repo_root = Path(__file__).parent.parent
    kotlin_golden = repo_root / "astrocore" / "src" / "test" / "resources" / "golden"
    kotlin_golden.mkdir(parents=True, exist_ok=True)

    cases = []

    # ------------------------------------------------------------------
    # 1. All 12 × 12 natal-Moon / Saturn-sign combos (Saturn only).
    #    This fully exercises sign_index_of, house_from_moon, and the
    #    Sade Sati phase logic for every possible pairing.
    # ------------------------------------------------------------------
    for moon_sign in range(12):
        for saturn_sign in range(12):
            saturn_lon = _mid_sign_lon(saturn_sign)
            r = report(moon_sign, {"Saturn": saturn_lon})
            cases.append({
                "label": f"moon={SIGNS_EN[moon_sign]} saturn={SIGNS_EN[saturn_sign]}",
                "natal_moon_sign_index": moon_sign,
                "transit_longitudes": {"Saturn": saturn_lon},
                "result": report_to_dict(r),
            })

    # ------------------------------------------------------------------
    # 2. Saturn at exact sign boundaries (0°, 30°, 60°, … 330°).
    #    Tests that the sign_index_of boundary handling is correct.
    # ------------------------------------------------------------------
    for moon_sign in [0, 3, 6, 9]:   # representative set of natal Moons
        for saturn_sign in range(12):
            saturn_lon = _boundary_lon(saturn_sign)
            r = report(moon_sign, {"Saturn": saturn_lon})
            cases.append({
                "label": f"boundary: moon={SIGNS_EN[moon_sign]} saturn_start_{SIGNS_EN[saturn_sign]}",
                "natal_moon_sign_index": moon_sign,
                "transit_longitudes": {"Saturn": saturn_lon},
                "result": report_to_dict(r),
            })

    # ------------------------------------------------------------------
    # 3. Saturn just before sign boundary (29.999°).
    # ------------------------------------------------------------------
    for moon_sign in [0, 6]:
        for saturn_sign in range(12):
            saturn_lon = _near_boundary_lon(saturn_sign)
            r = report(moon_sign, {"Saturn": saturn_lon})
            cases.append({
                "label": f"near-boundary: moon={SIGNS_EN[moon_sign]} saturn_end_{SIGNS_EN[saturn_sign]}",
                "natal_moon_sign_index": moon_sign,
                "transit_longitudes": {"Saturn": saturn_lon},
                "result": report_to_dict(r),
            })

    # ------------------------------------------------------------------
    # 4. Both Saturn + Jupiter present — exercises the hits list ordering
    #    and Jupiter-note generation.
    # ------------------------------------------------------------------
    combined_cases = [
        # Moon in Aries — classic Sade Sati Rising (Saturn in Pisces), Jupiter in 5th
        (0, {"Saturn": _mid_sign_lon(11), "Jupiter": _mid_sign_lon(4)}),
        # Moon in Taurus — Sade Sati Peak (Saturn in Taurus), Jupiter in 9th
        (1, {"Saturn": _mid_sign_lon(1),  "Jupiter": _mid_sign_lon(9)}),
        # Moon in Leo — Sade Sati Setting (Saturn in Virgo), Jupiter in 11th
        (4, {"Saturn": _mid_sign_lon(5),  "Jupiter": _mid_sign_lon(2)}),
        # Moon in Scorpio — NONE, Jupiter in 1st
        (7, {"Saturn": _mid_sign_lon(3),  "Jupiter": _mid_sign_lon(7)}),
        # Moon in Aquarius — RISING (Saturn in Capricorn), Jupiter in 7th
        (10, {"Saturn": _mid_sign_lon(9), "Jupiter": _mid_sign_lon(4)}),
        # Moon in Pisces — wrap-around: Saturn in Aquarius = 12th from Pisces
        (11, {"Saturn": _mid_sign_lon(10), "Jupiter": _mid_sign_lon(0)}),
    ]
    for moon_sign, transits in combined_cases:
        r = report(moon_sign, transits)
        cases.append({
            "label": f"both: moon={SIGNS_EN[moon_sign]} saturn={SIGNS_EN[int(list(transits.values())[0]//30)]} jupiter={SIGNS_EN[int(list(transits.values())[1]//30)]}",
            "natal_moon_sign_index": moon_sign,
            "transit_longitudes": transits,
            "result": report_to_dict(r),
        })

    # ------------------------------------------------------------------
    # 5. Empty transit map — NONE phase, no hits.
    # ------------------------------------------------------------------
    for moon_sign in [0, 6, 11]:
        r = report(moon_sign, {})
        cases.append({
            "label": f"empty: moon={SIGNS_EN[moon_sign]}",
            "natal_moon_sign_index": moon_sign,
            "transit_longitudes": {},
            "result": report_to_dict(r),
        })

    # ------------------------------------------------------------------
    # 6. Saturn only (no Jupiter) — hits list has exactly one entry.
    # ------------------------------------------------------------------
    for moon_sign in [0, 4, 8]:
        for saturn_sign in [moon_sign, (moon_sign + 11) % 12, (moon_sign + 1) % 12]:
            saturn_lon = _mid_sign_lon(saturn_sign)
            r = report(moon_sign, {"Saturn": saturn_lon})
            cases.append({
                "label": f"saturn-only: moon={SIGNS_EN[moon_sign]} saturn={SIGNS_EN[saturn_sign]}",
                "natal_moon_sign_index": moon_sign,
                "transit_longitudes": {"Saturn": saturn_lon},
                "result": report_to_dict(r),
            })

    # ------------------------------------------------------------------
    # Write outputs
    # ------------------------------------------------------------------
    transits_json = json.dumps(cases, indent=2)
    (engine_golden / "transits.json").write_text(transits_json)
    (kotlin_golden / "transits.json").write_text(transits_json)

    print(f"Wrote {len(cases)} transit test cases → transits.json")
    print(f"  engine/golden/ and astrocore/src/test/resources/golden/")

    # Sanity: count Sade Sati phase distribution
    from collections import Counter
    phases = Counter(c["result"]["sade_sati"] for c in cases)
    print(f"\nSade Sati phase distribution across all cases: {dict(phases)}")


if __name__ == "__main__":
    main()
