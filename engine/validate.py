"""Validation harness — the Step-1 non-negotiable.

Casts each fixture in testcases.json and compares our output field-by-field
against the `expected` block (which you fill from AstroSage). Compares the
discrete, unambiguous fields: sign, nakshatra, pada (and retrograde where given).
Degrees are not asserted — rounding differs between tools.

Exit code:
    0  -> all filled expectations matched (or nothing to check yet)
    1  -> at least one MISMATCH against a filled expectation

Run:
    .venv/bin/python validate.py
"""

import json
import sys
from pathlib import Path

from kundli import BirthInput, compute_chart

GREEN = "\033[32m"
RED = "\033[31m"
YELLOW = "\033[33m"
DIM = "\033[2m"
RESET = "\033[0m"

CHECK_FIELDS = ("sign", "nakshatra", "pada")


def _find_planet(chart_dict, name):
    for p in chart_dict["planets"]:
        if p["name"] == name:
            return p
    return None


def _cmp(label, computed, expected, extra=""):
    """Return (status, line). status in {'pass','fail','unverified'}."""
    if expected is None:
        return "unverified", (
            f"  {YELLOW}? {label:<26}{RESET} computed={computed!r}  "
            f"{DIM}(fill expected from AstroSage){RESET}{extra}"
        )
    if str(computed).lower() == str(expected).lower():
        return "pass", f"  {GREEN}✓ {label:<26}{RESET} {computed!r}{extra}"
    return "fail", (
        f"  {RED}✗ {label:<26}{RESET} computed={computed!r}  "
        f"expected={expected!r}{extra}"
    )


def validate_case(case) -> tuple[int, int, int]:
    inp = case["input"]
    b = BirthInput(**inp)
    chart = compute_chart(b)
    from kundli import chart_to_dict
    cd = chart_to_dict(chart)
    exp = case.get("expected", {})

    print(f"\n{inp['name']}")
    print(f"{DIM}  {cd['input']['date']} {cd['input']['time']} {inp['tz']} "
          f"| ayanamsa {cd['ayanamsa']} | eph {cd['ephemeris']}{RESET}")

    npass = nfail = nunv = 0

    def tally(status, line):
        nonlocal npass, nfail, nunv
        print(line)
        if status == "pass":
            npass += 1
        elif status == "fail":
            nfail += 1
        else:
            nunv += 1

    # Ascendant
    exp_asc = exp.get("ascendant", {})
    for f in CHECK_FIELDS:
        tally(*_cmp(f"Lagna {f}", cd["ascendant"][f], exp_asc.get(f)))

    # Planets
    exp_planets = exp.get("planets", {})
    for p in cd["planets"]:
        ep = exp_planets.get(p["name"], {})
        for f in CHECK_FIELDS:
            tally(*_cmp(f"{p['name']} {f}", p[f], ep.get(f)))
        if ep.get("retrograde") is not None:
            tally(*_cmp(f"{p['name']} retrograde", p["retrograde"],
                        ep.get("retrograde")))

    return npass, nfail, nunv


def main() -> None:
    path = Path(__file__).parent / "testcases.json"
    data = json.loads(path.read_text())

    total_pass = total_fail = total_unv = 0
    for case in data["cases"]:
        p, f, u = validate_case(case)
        total_pass += p
        total_fail += f
        total_unv += u

    print("\n" + "=" * 60)
    print(f"  {GREEN}{total_pass} passed{RESET}   "
          f"{RED}{total_fail} failed{RESET}   "
          f"{YELLOW}{total_unv} unverified{RESET}")
    print("=" * 60)
    if total_unv and not total_fail:
        print(f"{YELLOW}Fill the expected values in testcases.json from AstroSage, "
              f"then re-run to complete Step-1 validation.{RESET}")
    sys.exit(1 if total_fail else 0)


if __name__ == "__main__":
    main()
