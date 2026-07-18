"""Validation harness for Guna Milan matchmaking.

Computes each fixture pair in match_testcases.json and compares per-koota score,
total, and manglik flags against the `expected` block (filled from AstroSage's
Kundli Matching tool). Prioritise the lookup-matrix kootas — that's where vendor
tables diverge.

Exit code: 0 if no filled expectation mismatches, 1 otherwise.

Run:
    .venv/bin/python validate_match.py
"""

import json
import sys
from pathlib import Path

from kundli import BirthInput, compute_match, match_to_dict

GREEN = "\033[32m"
RED = "\033[31m"
YELLOW = "\033[33m"
DIM = "\033[2m"
RESET = "\033[0m"

# Which kootas rely on vendor-variable lookup tables (flag them in output).
LOOKUP_KOOTAS = {"Vashya", "Yoni", "Graha Maitri", "Gana"}


def _cmp(label, computed, expected, note=""):
    if expected is None:
        return "unverified", (
            f"  {YELLOW}? {label:<20}{RESET} computed={computed!r}  "
            f"{DIM}(fill from AstroSage){RESET}{note}")
    if abs(float(computed) - float(expected)) < 1e-9 \
            if _is_num(computed) and _is_num(expected) \
            else str(computed).lower() == str(expected).lower():
        return "pass", f"  {GREEN}✓ {label:<20}{RESET} {computed!r}{note}"
    return "fail", (
        f"  {RED}✗ {label:<20}{RESET} computed={computed!r}  "
        f"expected={expected!r}{note}")


def _is_num(v):
    return isinstance(v, (int, float))


def validate_pair(pair):
    groom = BirthInput(**pair["groom"])
    bride = BirthInput(**pair["bride"])
    md = match_to_dict(compute_match(groom, bride))
    exp = pair.get("expected", {})

    print(f"\n{pair['label']}")
    npass = nfail = nunv = 0

    def tally(status, line):
        nonlocal npass, nfail, nunv
        print(line)
        npass += status == "pass"
        nfail += status == "fail"
        nunv += status == "unverified"

    exp_kootas = exp.get("kootas", {})
    for k in md["kootas"]:
        note = f"  {DIM}[lookup-matrix]{RESET}" if k["name"] in LOOKUP_KOOTAS else ""
        tally(*_cmp(k["name"], k["score"], exp_kootas.get(k["name"]), note))

    tally(*_cmp("TOTAL", md["total"], exp.get("total")))
    tally(*_cmp("groom_manglik", md["mangal"]["groom_manglik"],
               exp.get("groom_manglik")))
    tally(*_cmp("bride_manglik", md["mangal"]["bride_manglik"],
               exp.get("bride_manglik")))
    return npass, nfail, nunv


def main():
    path = Path(__file__).parent / "match_testcases.json"
    data = json.loads(path.read_text())
    tp = tf = tu = 0
    for pair in data["pairs"]:
        p, f, u = validate_pair(pair)
        tp += p; tf += f; tu += u
    print("\n" + "=" * 60)
    print(f"  {GREEN}{tp} passed{RESET}   {RED}{tf} failed{RESET}   "
          f"{YELLOW}{tu} unverified{RESET}")
    print("=" * 60)
    if tu and not tf:
        print(f"{YELLOW}Fill expected values in match_testcases.json from "
              f"AstroSage's Kundli Matching tool, then re-run.{RESET}")
    sys.exit(1 if tf else 0)


if __name__ == "__main__":
    main()
