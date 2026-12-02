"""Export Tamil 10-porutham golden vectors from the Python reference.

Every Moon (nakshatra, sign) combination that can occur, for bride and groom,
full cross product. Result codes are in kundli.porutham.PORUTHAM_NAMES order.

Run:
    .venv/bin/python export_porutham_golden.py
Writes:
    golden/porutham.json
"""

import json
from fractions import Fraction
from pathlib import Path

from kundli.porutham import MATCH, NO, PARTIAL, PORUTHAM_NAMES, compute_porutham

NAK_ARC = Fraction(360, 27)
SIGN_ARC = Fraction(30)
CODE = {MATCH: "M", PARTIAL: "P", NO: "N"}


def moon_combos() -> list[tuple[int, int]]:
    combos = []
    for n in range(27):
        start, end = n * NAK_ARC, (n + 1) * NAK_ARC
        for s in range(12):
            if max(start, s * SIGN_ARC) < min(end, (s + 1) * SIGN_ARC):
                combos.append((n, s))
    return combos


def main() -> None:
    out = Path(__file__).parent / "golden"
    out.mkdir(exist_ok=True)

    combos = moon_combos()
    rows = []
    for bn, bs in combos:
        for gn, gs in combos:
            res = compute_porutham(bn, bs, gn, gs)
            rows.append({
                "bn": bn, "bs": bs, "gn": gn, "gs": gs,
                "r": [CODE[res.results[name]] for name in PORUTHAM_NAMES],
                "bride_rajju": res.bride_rajju,
                "groom_rajju": res.groom_rajju,
            })

    (out / "porutham.json").write_text(json.dumps(rows, separators=(",", ":")))
    print(f"{len(combos)} Moon combos; wrote {len(rows)} rows to {out}/porutham.json")


if __name__ == "__main__":
    main()
