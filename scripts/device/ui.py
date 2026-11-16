"""Minimal adb + uiautomator helpers for scripted checks of the Pushya app."""
import re
import subprocess
import time
import xml.etree.ElementTree as ET

PKG = "com.devstudioworks.pushya"


def _dismiss_anr(device, root):
    """Taps Wait on a system "isn't responding" dialog (slow emulators); True when it did."""
    texts = [n.get("text", "") for n in root.iter("node")]
    if not any("isn't responding" in t for t in texts):
        return False
    for n in root.iter("node"):
        if n.get("text") == "Wait":
            b = list(map(int, re.findall(r"\d+", n.get("bounds"))))
            device.adb("shell", "input", "tap", str((b[0] + b[2]) // 2), str((b[1] + b[3]) // 2))
            time.sleep(2)
            return True
    return False


class Device:
    def __init__(self, serial):
        self.serial = serial

    def adb(self, *args, check=True):
        return subprocess.run(["adb", "-s", self.serial, *args], capture_output=True, text=True, check=check).stdout

    def nodes(self):
        for _ in range(3):
            self.adb("shell", "uiautomator", "dump", "/sdcard/ui.xml", check=False)
            raw = self.adb("shell", "cat", "/sdcard/ui.xml", check=False)
            if raw.strip().startswith("<?xml"):
                break
            time.sleep(1)
        root = ET.fromstring(raw[raw.index("<?xml"):])
        if _dismiss_anr(self, root):
            return self.nodes()
        out = []
        for n in root.iter("node"):
            b = list(map(int, re.findall(r"\d+", n.get("bounds", "[0,0][0,0]"))))
            out.append({
                "text": n.get("text", ""),
                "desc": n.get("content-desc", ""),
                "id": n.get("resource-id", ""),
                "center": ((b[0] + b[2]) // 2, (b[1] + b[3]) // 2),
            })
        return out

    def texts(self):
        return [v for n in self.nodes() for v in (n["text"], n["desc"]) if v]

    def find(self, label, exact=True, last=False):
        nodes = self.nodes()
        for n in (reversed(nodes) if last else nodes):
            for v in (n["text"], n["desc"]):
                if v and (v == label if exact else label in v):
                    return n
        return None

    def tap(self, label, exact=True, wait=2.0, last=False):
        n = self.find(label, exact, last)
        if n is None:
            raise AssertionError(f"not on screen: {label!r}")
        self.adb("shell", "input", "tap", *map(str, n["center"]))
        time.sleep(wait)

    def size(self):
        w, h = re.search(r"(\d+)x(\d+)", self.adb("shell", "wm", "size")).groups()
        return int(w), int(h)

    def swipe(self, up=True):
        w, h = self.size()
        a, b = int(h * 0.75), int(h * 0.30)
        y1, y2 = (a, b) if up else (b, a)
        self.adb("shell", "input", "swipe", str(w // 2), str(y1), str(w // 2), str(y2), "400")
        time.sleep(1.2)

    def scroll_to(self, label, exact=True, max_swipes=10):
        for _ in range(max_swipes):
            if self.find(label, exact):
                return
            self.swipe(up=True)
        raise AssertionError(f"not found after scrolling: {label!r}")

    def collect_all(self, max_swipes=15):
        seen, order = set(), []
        for _ in range(max_swipes):
            before = len(order)
            for t in self.texts():
                if t not in seen:
                    seen.add(t)
                    order.append(t)
            if len(order) == before:
                break
            self.swipe(up=True)
        return order

    def back(self, wait=2.0):
        self.adb("shell", "input", "keyevent", "BACK")
        time.sleep(wait)

    def wait_for(self, label, timeout=15, exact=True):
        end = time.time() + timeout
        while time.time() < end:
            if self.find(label, exact):
                return True
            time.sleep(1)
        raise AssertionError(f"timed out waiting for {label!r}")

    def screenshot(self, path):
        with open(path, "wb") as f:
            f.write(subprocess.run(["adb", "-s", self.serial, "exec-out", "screencap", "-p"], capture_output=True, check=True).stdout)
