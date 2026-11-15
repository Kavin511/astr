"""Scripted check of the 1.1.1 free tier on a device that already has a chart and the app in Tamil.

Usage: python3 -I scripts/device/free_tier_check.py <adb-serial>
Writes scripts/device/runs/<timestamp>/results.md plus one screenshot per case.

Oracles: section headings are read from the engine's Tamil phrase tables (PhrasesTa.kt,
ScorePhrasesTa.kt); the locked-tail marker is ReadingStrings.lockedDescription (Tamil). The
expected free counts mirror ReadingAccess: 2 for long premium readings, 1 for the short ones,
everything for TODAY, WEEK and PERSONALITY.
"""
import datetime
import os
import re
import sys
import time

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from ui import PKG, Device  # noqa: E402

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", ".."))
CORE = os.path.join(ROOT, "astrocore/src/main/kotlin/com/astroveda/core")

READINGS_TAB = "ராசிபலன்"
FREE_PREVIEW = "இலவச முன்னோட்டம்"
WEEK, MONTH, CAREER = "இந்த வாரம்", "இந்த மாதம்", "தொழில்"
# card title -> True when the card should carry the free-preview badge
LIST_TOPICS = {
    "இன்று": False, WEEK: False, MONTH: True, "இந்த ஆண்டு": True, "ஆளுமை": False,
    CAREER: True, "காதல்": True, "திருமணம்": True, "செல்வம்": True, "உடல்நலம்": True,
    "குடும்பம்": True, "கல்வி": True, "பரிகாரங்கள்": True,
}


def tamil_headings():
    hdg = re.findall(r'hdg\w+ = "([^"]+)"', open(os.path.join(CORE, "PhrasesTa.kt"), encoding="utf-8").read())
    area = open(os.path.join(CORE, "ScorePhrasesTa.kt"), encoding="utf-8").read()
    area = area[area.index("areaHeading"):area.index("bandLine")]
    return set(hdg) | set(re.findall(r'to "([^"]+)"', area))


def locked_marker():
    src = open(os.path.join(ROOT, "app/src/main/java/com/astroveda/app/ui/reports/ReadingStrings.kt"), encoding="utf-8").read()
    return re.findall(r'lockedDescription = "([^"]+)"', src)[4]  # hi, bn, te, mr, ta order


def main(serial):
    d = Device(serial)
    run = os.path.join(os.path.dirname(os.path.abspath(__file__)), "runs", datetime.datetime.now().strftime("%Y%m%d-%H%M%S"))
    os.makedirs(run)
    headings, locked = tamil_headings(), locked_marker()
    version = re.search(r"versionName=(\S+)", d.adb("shell", "dumpsys", "package", PKG)).group(1)
    results = []

    def case(name, fn):
        try:
            detail = fn()
            results.append((name, "PASS", detail))
        except AssertionError as e:
            results.append((name, "FAIL", str(e)))
        d.screenshot(os.path.join(run, re.sub(r"\W+", "_", name) + ".png"))

    def open_list():
        d.adb("shell", "am", "force-stop", PKG)
        d.adb("shell", "monkey", "-p", PKG, "-c", "android.intent.category.LAUNCHER", "1")
        d.wait_for(READINGS_TAB, timeout=30)
        d.tap(READINGS_TAB, wait=3, last=True)
        for _ in range(6):
            d.swipe(up=False)

    def reading(title, expect_free, expect_locked):
        open_list()
        d.scroll_to(title)
        d.tap(title, wait=4)
        texts = d.collect_all()
        shown = [t for t in texts if t in headings]
        is_locked = locked in texts
        assert is_locked == expect_locked, f"locked tail shown={is_locked}, expected {expect_locked}; headings={shown}"
        if expect_free is None:
            assert len(shown) >= 5, f"expected the whole reading, saw headings {shown}"
        else:
            assert len(shown) == expect_free, f"expected {expect_free} free sections, saw {shown}"
        return f"free headings {shown}; locked tail {'shown' if is_locked else 'absent'}"

    def readings_list():
        open_list()
        labels = {}
        for _ in range(8):
            texts = d.texts()
            for i, t in enumerate(texts[:-2]):
                if t in LIST_TOPICS and texts[i + 1] and texts[i + 2]:
                    labels.setdefault(t, texts[i + 2])
            if len(labels) == len(LIST_TOPICS):
                break
            d.swipe(up=True)
        missing = set(LIST_TOPICS) - set(labels)
        assert not missing, f"cards not found: {missing}"
        wrong = {t: l for t, l in labels.items() if (l == FREE_PREVIEW) != LIST_TOPICS[t]}
        assert not wrong, f"wrong badge on: {wrong}"
        return "; ".join(f"{t}: {l}" for t, l in labels.items())

    def paywall_price():
        open_list()
        d.scroll_to(MONTH)
        d.tap(MONTH, wait=4)
        d.scroll_to("பிரீமியம் பார்க்க")
        d.tap("பிரீமியம் பார்க்க", wait=5)
        texts = d.texts()
        prices = [t for t in texts if "₹" in t]
        assert prices, "no price on paywall"
        assert not any("199" in t for t in prices), f"old price still shown: {prices}"
        return f"prices shown: {prices}"

    case("Readings list: week free, others preview", readings_list)
    case("Week reading fully free", lambda: reading(WEEK, None, False))
    case("Month reading shows 2 sections", lambda: reading(MONTH, 2, True))
    case("Career reading shows 2 sections", lambda: reading(CAREER, 2, True))
    case("Paywall price is not 199", paywall_price)

    with open(os.path.join(run, "results.md"), "w", encoding="utf-8") as f:
        f.write(f"# Free tier check — {PKG} {version} on {serial}\n\n| Case | Result | Detail |\n|---|---|---|\n")
        for name, res, detail in results:
            f.write(f"| {name} | {res} | {detail.replace('|', '/')} |\n")
    print(open(os.path.join(run, "results.md"), encoding="utf-8").read())
    print("run folder:", run)
    return 0 if all(r == "PASS" for _, r, _ in results) else 1


if __name__ == "__main__":
    sys.exit(main(sys.argv[1]))
