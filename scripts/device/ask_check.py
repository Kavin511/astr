"""Scripted check of Ask Pushya on a debug build (answers come from the debug mock).

Usage: python3 -I scripts/device/ask_check.py <adb-serial>
Starts from a clean app (pm clear), onboards in English with a made-up profile, then checks the
Ask flow. Oracles are the app's own saved data read with run-as (shared_prefs/ask.xml and
ask_allowance.xml); screen text is used only to find controls. Writes
scripts/device/runs/<timestamp>-ask/results.md plus a screenshot per case.
"""
import datetime
import os
import re
import sys
import time

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from ui import PKG, Device  # noqa: E402

FREE_LIMIT = 3


def prefs(d, name):
    return d.adb("shell", "run-as", PKG, "cat", f"shared_prefs/{name}.xml", check=False)


def entries(d):
    xml = prefs(d, "ask")
    m = re.search(r'name="entries">(.*?)</string>', xml, re.S)
    return [] if not m else re.findall(r'&quot;q&quot;:&quot;([a-z_]+)&quot;', m.group(1))


def used(d):
    m = re.search(r'name="used" value="(\d+)"', prefs(d, "ask_allowance"))
    return int(m.group(1)) if m else 0


def hide_kb(d):
    if "mInputShown=true" in d.adb("shell", "dumpsys", "input_method"):
        d.adb("shell", "input", "keyevent", "BACK")
        time.sleep(1)


def slow(d, text):
    for ch in text:
        d.adb("shell", "input", "text", ch)
        time.sleep(0.3)


def onboard(d):
    d.adb("shell", "pm", "clear", PKG)
    d.adb("shell", "am", "start", "-n", f"{PKG}/com.astroveda.app.MainActivity")
    d.wait_for("English, English", timeout=40)
    d.tap("English, English", wait=3)
    d.scroll_to("Agree & continue")
    d.tap("Agree & continue", wait=4)
    # Allow the notification permission dialog if Android shows one.
    if d.find("Don't allow"):
        d.tap("Don't allow", wait=2)


def enter_birth(d):
    d.scroll_to("Select date")
    d.tap("Select date", wait=2)
    d.tap("Switch to text input mode", wait=1)
    d.adb("shell", "input", "text", "08121992")
    time.sleep(1)
    d.tap("OK", wait=2)
    d.tap("Select time", wait=2)
    d.tap("AM", wait=1)
    d.tap("6 o'clock", wait=1)
    d.tap("45 minutes", wait=1)
    d.tap("OK", wait=2)
    d.scroll_to("Place of birth")
    d.tap("Place of birth", wait=1)
    slow(d, "Madurai")
    time.sleep(3)
    hide_kb(d)
    n = [x for x in d.nodes() if x["text"] == "Tamil Nadu"][0]
    d.adb("shell", "input", "tap", *map(str, n["center"]))
    time.sleep(2)
    d.scroll_to("Get my readings")
    d.tap("Get my readings", wait=8)
    d.scroll_to("Continue")
    d.tap("Continue", wait=3)
    if d.find("Not now"):
        d.tap("Not now", wait=3)


def main(serial):
    d = Device(serial)
    run = os.path.join(os.path.dirname(os.path.abspath(__file__)), "runs",
                       datetime.datetime.now().strftime("%Y%m%d-%H%M%S") + "-ask")
    os.makedirs(run)
    results = []

    def case(name, fn):
        try:
            results.append((name, "PASS", fn() or ""))
        except Exception as e:  # noqa: BLE001 — every failure is a case result
            results.append((name, "FAIL", f"{type(e).__name__}: {e}"))
        d.screenshot(os.path.join(run, re.sub(r"\W+", "_", name)[:60] + ".png"))

    def open_ask():
        d.tap("Ask", wait=3, last=True)
        for _ in range(4):
            d.swipe(up=False)

    def ask_first_question():
        before = used(d)
        q = [n for n in d.nodes() if n["text"].endswith("?")][0]
        d.adb("shell", "input", "tap", *map(str, q["center"]))
        for _ in range(20):
            time.sleep(1)
            if used(d) > before:
                return q["text"]
        raise AssertionError(f"no answer saved after asking {q['text']!r}")

    onboard(d)

    def no_chart():
        open_ask()
        assert d.find("Add your birth details first", exact=False), "need-chart card missing"
        assert not d.find("I'm 18 or older — continue"), "consent shown before a chart exists"
        d.tap("Create my kundli", wait=3)
        assert d.find("Kundli", exact=True), "Create my kundli did not open Kundli"
        return "need-chart card shown; button opens Kundli"
    case("Ask without a chart asks for birth details", no_chart)

    d.tap("Today", wait=3, last=True)
    enter_birth(d)

    def consent_gate():
        open_ask()
        assert d.find("I'm 18 or older — continue"), "consent card missing"
        assert not any(n["text"].endswith("?") for n in d.nodes()), "questions shown before consent"
        assert 'consent_v1" value="true"' not in prefs(d, "ask")
        d.tap("I'm 18 or older — continue", wait=2)
        assert 'consent_v1" value="true"' in prefs(d, "ask"), "consent not saved"
        return "questions hidden until 18+ consent; consent saved"
    case("18+ consent gates the questions", consent_gate)

    def first_answer():
        assert d.find(f"{FREE_LIMIT} of {FREE_LIMIT} free answers left today"), "allowance line missing"
        asked = ask_first_question()
        assert entries(d) == ["day_focus"], f"saved entries {entries(d)}"
        assert used(d) == 1
        assert d.find(f"{FREE_LIMIT - 1} of {FREE_LIMIT} free answers left today"), "allowance not updated"
        return f"asked {asked!r}; 1 entry saved; allowance 2 of 3"
    case("Answer is saved and counted", first_answer)

    def limit_and_paywall():
        d.tap("Career", wait=2)
        ask_first_question()
        d.tap("Money", wait=2)
        ask_first_question()
        assert used(d) == FREE_LIMIT, f"used {used(d)}"
        assert d.find("You've used today's free answers"), "limit card missing"
        # "Money" is selected; its unasked question must no longer be offered.
        assert not d.find("What helps me save and grow money?"), "questions still offered at the limit"
        d.tap("Get more answers — 7 days free", wait=4)
        assert d.find("Pushya Premium", exact=False), "paywall did not open"
        d.back(wait=2)
        return f"3 answers used; limit card shown; CTA opens Premium; entries {entries(d)}"
    case("Free limit shows the paywall", limit_and_paywall)

    def rate_and_report():
        open_ask()
        d.scroll_to("Helpful")
        d.tap("Helpful", wait=2)
        assert '&quot;r&quot;:1' in prefs(d, "ask"), "rating not saved"
        d.tap("Report this answer", wait=2)
        assert d.find("What's wrong with this answer?"), "report dialog missing"
        d.tap("Wrong or confusing", wait=3)
        d.adb("shell", "input", "keyevent", "BACK")
        time.sleep(2)
        return "thumbs-up saved as rating 1; report dialog offers reasons"
    case("Rate and report an answer", rate_and_report)

    def today_entry():
        d.adb("shell", "am", "start", "-n", f"{PKG}/com.astroveda.app.MainActivity")
        time.sleep(2)
        d.tap("Today", wait=3, last=True)
        d.scroll_to("Ask Pushya about your day")
        d.tap("Ask Pushya about your day", wait=3)
        assert d.find("Ask Pushya", exact=True), "Ask screen not opened"
        return "Today button opens Ask"
    case("Today has an Ask entry point", today_entry)

    def profile_icon():
        d.tap("Profile", wait=3)
        assert d.find("Settings", exact=False), "Profile not opened from the top bar"
        return "top-bar icon opens Profile"
    case("Profile moved to the top bar", profile_icon)

    with open(os.path.join(run, "results.md"), "w", encoding="utf-8") as f:
        f.write(f"# Ask Pushya check — {PKG} on {serial}\n\n| Case | Result | Detail |\n|---|---|---|\n")
        for name, res, detail in results:
            f.write(f"| {name} | {res} | {str(detail).replace('|', '/')} |\n")
    print(open(os.path.join(run, "results.md"), encoding="utf-8").read())
    print("run folder:", run)
    return 0 if all(r == "PASS" for _, r, _ in results) else 1


if __name__ == "__main__":
    sys.exit(main(sys.argv[1]))
