"""Export D9 Navamsa and D10 Dasamsa golden vectors from the Python reference.

Ground truth for the on-device Kotlin Varga port: the Kotlin engine must
reproduce these sign-index values for every input longitude in the test vectors.

The varga formulas are pure sign arithmetic — no ephemeris — so the vectors
cover:
  - Every sign boundary (0°, 30°, 60°, … 330°)
  - Mid-sign values (15° into each sign)
  - Near-boundary values just before the sign boundary (29.9999°, etc.)
  - Navamsa part boundaries (multiples of 30/9 ≈ 3.333°)
  - Dasamsa part boundaries (multiples of 3°)
  - Specific edge cases: 0°, 360° (wrap), just above 0°, negative (wrap)

Run:
    .venv/bin/python export_varga_golden.py
Writes:
    engine/golden/varga_d9.json
    engine/golden/varga_d10.json
    astrocore/src/test/resources/golden/varga_d9.json
    astrocore/src/test/resources/golden/varga_d10.json
"""

import json
from pathlib import Path

from kundli.varga import navamsa_sign_index, dasamsa_sign_index

# ---------------------------------------------------------------------------
# Test input longitudes
# ---------------------------------------------------------------------------

def _build_test_longitudes() -> list[float]:
    """Produce a spread of longitudes covering all signs, boundaries, and parts."""
    lons: list[float] = []

    # Every sign boundary (0°, 30°, 60°, …, 330°) — start of each sign
    for sign in range(12):
        lons.append(float(sign * 30))

    # Just past each sign boundary — first degree of each sign
    for sign in range(12):
        lons.append(sign * 30.0 + 0.001)

    # Mid-sign for each sign (15° in)
    for sign in range(12):
        lons.append(sign * 30.0 + 15.0)

    # Just before each sign boundary (29.9999°)
    for sign in range(12):
        lons.append(sign * 30.0 + 29.9999)

    # Navamsa part boundaries within each sign: parts start at k*(30/9) for k=0..8
    navamsa_arc = 30.0 / 9.0
    for sign in range(12):
        for part in range(9):
            lons.append(sign * 30.0 + part * navamsa_arc)              # exact boundary
            lons.append(sign * 30.0 + part * navamsa_arc + 0.1)        # just past
            lons.append(sign * 30.0 + (part + 1) * navamsa_arc - 0.01) # just before next

    # Dasamsa part boundaries within each sign: parts start at k*3 for k=0..9
    for sign in range(12):
        for part in range(10):
            lons.append(sign * 30.0 + part * 3.0)             # exact boundary
            lons.append(sign * 30.0 + part * 3.0 + 0.05)     # just past
            lons.append(sign * 30.0 + (part + 1) * 3.0 - 0.01) # just before next

    # Special wrap-around cases
    lons.append(360.0)    # wraps to Aries 0°
    lons.append(359.9999) # last instant of Pisces
    lons.append(720.0)    # double wrap
    lons.append(-360.0)   # negative wrap → 0° Aries
    lons.append(-0.001)   # negative, wraps to late Pisces

    # Deduplicate, clamp to avoid floating-point exact duplication confusion,
    # and sort for readability.
    seen: set[float] = set()
    unique: list[float] = []
    for lon in lons:
        rounded = round(lon, 6)
        if rounded not in seen:
            seen.add(rounded)
            unique.append(rounded)

    unique.sort()
    return unique


# ---------------------------------------------------------------------------
# Export
# ---------------------------------------------------------------------------

def main() -> None:
    engine_golden = Path(__file__).parent / "golden"
    engine_golden.mkdir(exist_ok=True)

    # Path from this script to the astrocore test resources
    repo_root = Path(__file__).parent.parent
    kotlin_golden = repo_root / "astrocore" / "src" / "test" / "resources" / "golden"
    kotlin_golden.mkdir(parents=True, exist_ok=True)

    lons = _build_test_longitudes()

    # --- D9 Navamsa vectors ---
    d9_vectors = []
    for lon in lons:
        result = navamsa_sign_index(lon)
        d9_vectors.append({
            "longitude": lon,
            "expected_sign_index": result,
        })

    d9_json = json.dumps(d9_vectors, indent=2)
    (engine_golden / "varga_d9.json").write_text(d9_json)
    (kotlin_golden / "varga_d9.json").write_text(d9_json)

    # --- D10 Dasamsa vectors ---
    d10_vectors = []
    for lon in lons:
        result = dasamsa_sign_index(lon)
        d10_vectors.append({
            "longitude": lon,
            "expected_sign_index": result,
        })

    d10_json = json.dumps(d10_vectors, indent=2)
    (engine_golden / "varga_d10.json").write_text(d10_json)
    (kotlin_golden / "varga_d10.json").write_text(d10_json)

    print(f"Wrote {len(d9_vectors)} D9 vectors  → varga_d9.json")
    print(f"Wrote {len(d10_vectors)} D10 vectors → varga_d10.json")
    print(f"  engine/golden/ and astrocore/src/test/resources/golden/")

    # Quick sanity dump of the first few entries.
    print("\nSample D9 entries:")
    for v in d9_vectors[:6]:
        print(f"  lon={v['longitude']:8.4f}  navamsa_sign={v['expected_sign_index']}")
    print("\nSample D10 entries:")
    for v in d10_vectors[:6]:
        print(f"  lon={v['longitude']:8.4f}  dasamsa_sign={v['expected_sign_index']}")


if __name__ == "__main__":
    main()
