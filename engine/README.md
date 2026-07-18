# Kundli Engine (reference implementation)

Step 1 of the build sequence — the **calculation foundation**. Given birth
date/time/place, it casts a Vedic natal chart (kundli): planetary positions,
signs (rashi), nakshatras + padas, ascendant (lagna), and whole-sign houses.

This is the **golden reference**. It's built in Python + `pyswisseph` (a thin
binding over the same Swiss Ephemeris C library the incumbents use) so it's the
fastest path to a *provably correct* chart. A later on-device Kotlin port (Java
Swiss Ephemeris) is validated against this — not guessed.

## Trust-critical config (audit these)

Everything below is a deliberate choice. The wrong choice makes the chart look
"wrong" to a Vedic user even though the astronomy is correct. All live in one
place: the top of `kundli/engine.py`.

| Setting | Value | Why |
|---|---|---|
| Ayanamsa | **Lahiri** (`SIDM_LAHIRI`) | Indian market standard |
| Rahu/Ketu | **Mean node** | Matches AstroSage default |
| Houses | **Whole-sign** (bhava = rashi) | Standard Vedic convention |
| Zodiac | **Sidereal** | Vedic, not tropical |
| Ephemeris | Swiss files if present, else Moshier | Self-contained fallback, arcsec-accurate |

## Setup

```bash
python3 -m venv .venv
.venv/bin/python -m pip install -r requirements.txt
```

## Use

```bash
.venv/bin/python cast.py            # cast the demo birth (readable table)
.venv/bin/python cast.py --json     # JSON output
```

```python
from kundli import BirthInput, compute_chart, chart_to_dict

b = BirthInput(year=1990, month=1, day=1, hour=12, minute=0, second=0,
               tz="Asia/Kolkata", lat=28.6139, lon=77.2090, name="Someone")
chart = compute_chart(b)
print(chart_to_dict(chart))
```

`BirthInput` takes **local wall-clock time** at the birth place plus an IANA
timezone (`Asia/Kolkata`) and decimal lat/lon. Local→UT conversion (incl.
historical DST) happens in `kundli/timeutil.py`.

## Validation — the Step-1 non-negotiable

**Do not build features on top of this until validation passes.** The engine must
match what a Vedic user sees in the tools they already trust.

1. Open `testcases.json`. For each case, cast the *same* birth data in
   [AstroSage's free kundli](https://www.astrosage.com/kundli/).
2. Fill each `expected` field (sign / nakshatra / pada per planet + lagna) from
   AstroSage — **not** from this engine (that would be circular).
3. Run the harness:

   ```bash
   .venv/bin/python validate.py
   ```

   - ✓ green = matches AstroSage
   - ✗ red = MISMATCH → investigate before proceeding
   - ? yellow = expected not filled yet

Exit code is non-zero if any filled expectation mismatches (CI-friendly).

### If something mismatches

Almost every mismatch traces to one of the config choices above:

| Symptom | Likely cause |
|---|---|
| Every sign off by a bit / whole nakshatra shifted | Ayanamsa variant |
| Rahu/Ketu position differs | Mean vs true node |
| Lagna wrong, planets right | Timezone/DST or lat/lon of birth place |
| House numbers differ | House-system convention |

## Matchmaking — Guna Milan (Ashtakoot)

Built on the engine. 36-point compatibility across 8 kootas + Mangal Dosha.

```bash
.venv/bin/python match.py            # readable report for the demo pair
.venv/bin/python match.py --json     # JSON output
```

```python
from kundli import BirthInput, compute_match, match_to_dict
m = compute_match(groom_birthinput, bride_birthinput)
print(match_to_dict(m))
```

### Koota confidence — validate the lookup-matrix ones first

| Koota | Max | Kind |
|---|---|---|
| Varna, Tara, Bhakoot, Nadi | 1/3/7/8 | **Rule-based** — high confidence |
| Vashya, Yoni, Graha Maitri, Gana | 2/4/5/6 | **Lookup-matrix** — published tables vary by vendor; **must validate** |

The rule-based kootas are unambiguous. The lookup-matrix kootas use standard
tables that differ subtly between astrology software — treat a mismatch there as
a table fix, not an engine bug. (Also: Vashya for Sagittarius/Capricorn uses a
whole-sign approximation of split-sign rules — a known validation point.)

### Validate matchmaking

Same discipline as the kundli engine. Fill `match_testcases.json` from
[AstroSage's Kundli Matching tool](https://www.astrosage.com/horoscopematching/),
then:

```bash
.venv/bin/python validate_match.py
```

Asserts per-koota score, total, and manglik flags. Green = matches AstroSage.

## Files

```
kundli/
  constants.py       signs, nakshatras, grahas (fixed definitions)
  timeutil.py        local time + place -> Julian Day UT
  engine.py          the engine + the locked config block
  matchmaking.py     Guna Milan (8 kootas) + Mangal Dosha + koota tables
cast.py              CLI: cast a chart
match.py             CLI: run matchmaking on two births
validate.py          kundli validation harness
validate_match.py    matchmaking validation harness
testcases.json       kundli fixtures (fill expected from AstroSage)
match_testcases.json matchmaking fixtures (fill expected from AstroSage)
requirements.txt     pinned deps
```

## Scope / not yet included

Casts the **rashi (D1) chart** and runs **Guna Milan matchmaking**. Deliberately
deferred to later modules: Vimshottari **dasha** timeline and **divisional charts**
(D9 Navamsa etc.). The eventual **on-device Kotlin port** (per the hybrid
architecture) is validated against this Python reference.
