"""Scripted check of the Today "Good day to start" card on a debug build.

Usage: engine/.venv/bin/python -I scripts/device/good_for_check.py <adb-serial>
Needs a rootable emulator (the device clock is set per case). Onboards a made-up profile
(Madurai), reads back the birth details the app saved, then for each date sets the clock to 10:00 IST, relaunches the app
and reads the card. The oracle is the independent Python reference
(engine/export_timing_golden.py `day`) for that date, profile and place; screen text is read only
to compare. Writes scripts/device/runs/<timestamp>-goodfor/results.md plus a screenshot per case.
"""
import datetime
import os
import re
import struct
import sys
import subprocess
import time

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
sys.path.insert(0, os.path.join(HERE, "..", "..", "engine"))
import export_timing_golden as ref  # noqa: E402
from ask_check import enter_birth, onboard  # noqa: E402
from ui import PKG, Device  # noqa: E402

TITLE = "Good day to start"
NAMES = {"CAREER": "Job & career", "MARRIAGE": "Marriage & engagement", "PROPERTY": "Property & home",
         "VEHICLE": "Vehicle", "FINANCE": "Money & investments"}
REASONS = [("chandra", "Not for new starts: Chandrashtama, the Moon is 8th from your Moon sign."),
           ("naidhana", "Not for new starts: today's star is Vadha tara from your birth star."),
           ("amavasya", "Not for new starts: today is Amavasya."),
           ("rikta", "Not for new starts: today is a Rikta tithi.")]
ROUTINE = "Fine for routine work. Save big starts for a stronger day."
MERCURY = "Mercury is retrograde: read agreements twice before signing."


def pick_dates(profile):
    """The first day of each outcome (each reason, routine, chips, chips + Mercury note), Dec 2026 – Mar 2027."""
    picked = {}
    day = datetime.date(2026, 12, 1)
    while day < datetime.date(2027, 4, 1):
        lines = expected(day, profile)
        kind = lines[0] if lines[0] in (ROUTINE, *(t for _, t in REASONS)) else "chips"
        if lines[-1] == MERCURY:
            kind += "+mercury"
        picked.setdefault(kind, day)
        day += datetime.timedelta(days=1)
    return sorted(picked.values())


def _varint(b, i):
    r = s = 0
    while True:
        x = b[i]
        i += 1
        r |= (x & 0x7F) << s
        s += 7
        if x < 0x80:
            return r, i


def _fields(b):
    i, out = 0, []
    while i < len(b):
        k, i = _varint(b, i)
        w = k & 7
        if w == 0:
            v, i = _varint(b, i)
        elif w == 2:
            n, i = _varint(b, i)
            v, i = b[i:i + n], i + n
        elif w == 1:
            v, i = struct.unpack("<d", b[i:i + 8])[0], i + 8
        else:
            v, i = struct.unpack("<f", b[i:i + 4])[0], i + 4
        out.append(v)
    return out


def saved_profile(d):
    """The birth profile as the app saved it (Preferences DataStore astr_profile)."""
    raw = subprocess.run(["adb", "-s", d.serial, "exec-out", "run-as", PKG, "cat",
                          "files/datastore/astr_profile.preferences_pb"], capture_output=True, check=True).stdout
    p = {}
    for entry in _fields(raw):
        key, value = _fields(entry)
        v = _fields(value)[0]
        p[key.decode()] = v.decode() if isinstance(v, bytes) else v
    return p


def expected(date, profile):
    birth = dict(y=profile["year"], mo=profile["month"], d=profile["day"], h=profile["hour"], mi=profile["minute"],
                 tz=profile["tz"], lat=profile["lat"], lon=profile["lon"])
    place = dict(lat=profile["lat"], lon=profile["lon"], tz=profile["tz"])
    _, _, planets = ref.natal(birth)
    moon_sign, birth_nak = ref.sign(planets["Moon"]), int(planets["Moon"] // ref.ARC)
    r = ref.day(date, place, moon_sign, birth_nak)
    hit = dict(chandra=r["chandra_bala"] == 8, naidhana=r["tara"] == 6, amavasya=r["tithi"] == 29,
               rikta=r["tithi"] % 15 in (3, 8, 13))
    reason = next((text for key, text in REASONS if hit[key]), None)
    good = [p for p, s in sorted(((p, s) for p, s in r["scores"].items() if p != "GENERAL" and s is not None and s >= 6),
                                 key=lambda x: -x[1])]
    lines = [reason] if reason else ([NAMES[p] for p in good] if good else [ROUTINE])
    if reason is None and r["mercury_retro"]:
        lines.append(MERCURY)
    return lines


def card(d):
    d.scroll_to(TITLE)
    d.swipe(up=True)
    texts = [n["text"] for n in d.nodes() if n["text"]]
    if TITLE not in texts:
        d.swipe(up=False)
        texts = [n["text"] for n in d.nodes() if n["text"]]
    i = texts.index(TITLE)
    out = []
    for t in texts[i + 1:]:
        if t == "Panchang":
            break
        out.append(t)
    return out


def set_clock(d, date):
    d.adb("shell", "settings", "put", "global", "auto_time", "0")
    d.adb("shell", "date", date.strftime("%m%d1000%Y.00"))
    d.adb("shell", "am", "force-stop", PKG)
    d.adb("shell", "am", "start", "-n", f"{PKG}/com.astroveda.app.MainActivity")
    d.wait_for("Your day", timeout=40)


def main(serial):
    d = Device(serial)
    d.adb("root", check=False)
    time.sleep(2)
    run = os.path.join(HERE, "runs", datetime.datetime.now().strftime("%Y%m%d-%H%M%S") + "-goodfor")
    os.makedirs(run)
    results = []
    onboard(d)
    d.tap("Today", wait=3, last=True)
    enter_birth(d)
    profile = saved_profile(d)
    results.append(("Profile read from the app", "PASS",
                    f"{profile['day']}-{profile['month']}-{profile['year']} {profile['hour']}:{profile['minute']:02d} "
                    f"at {profile['lat']:.4f}, {profile['lon']:.4f}"))
    for date in pick_dates(profile):
        iso = date.isoformat()
        name = f"{iso} matches the reference"
        try:
            set_clock(d, date)
            want, got = expected(date, profile), card(d)
            assert got[:len(want)] == want and len(got) == len(want), f"expected {want}, got {got}"
            results.append((name, "PASS", " · ".join(got)))
        except Exception as e:  # noqa: BLE001 — every failure is a case result
            results.append((name, "FAIL", f"{type(e).__name__}: {e}"))
        d.screenshot(os.path.join(run, re.sub(r"\W+", "_", iso) + ".png"))
    d.adb("shell", "settings", "put", "global", "auto_time", "1")
    with open(os.path.join(run, "results.md"), "w") as fh:
        fh.write(f"# Good-for card check — {serial}\n\n| Case | Result | Detail |\n|---|---|---|\n")
        for n, r, detail in results:
            fh.write(f"| {n} | {r} | {detail} |\n")
    for n, r, detail in results:
        print(f"{r}  {n}  {detail}")
    print(run)
    sys.exit(0 if all(r == "PASS" for _, r, _ in results) else 1)


if __name__ == "__main__":
    main(sys.argv[1])
