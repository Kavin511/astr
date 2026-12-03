"""Device driver for the scripted suites that drives through LoopDrive's Appium/UiAutomator2 layer.

Same API as ui.Device, so a suite switches by constructing LoopDevice instead. The page is read
from the Appium session (no `uiautomator dump`), and taps, swipes and Back go through UiAutomator2
gestures. adb is still used for setup and oracles (sqlite, prefs, clock). Reuses the Appium server
LoopDrive runs on :4723, or starts it from the LoopDrive plugin's own install the way its MCP
server does. One session per device: don't run this while LoopDrive's MCP tools hold the device.
"""
import base64
import glob
import json
import os
import re
import subprocess
import time
import urllib.request
import xml.etree.ElementTree as ET

from ui import Device

PORT = int(os.environ.get("LOOP_APPIUM_PORT", "4723"))
BASE = f"http://127.0.0.1:{PORT}"


def _plugin_dir():
    found = sorted(glob.glob(os.path.expanduser("~/.claude/plugins/cache/loop-drive/loop-drive/*/mcp/appium-driver.mjs")))
    if not found:
        raise RuntimeError("LoopDrive plugin not found under ~/.claude/plugins/cache/loop-drive")
    return os.path.dirname(os.path.dirname(found[-1]))


def _call(method, path, body=None, timeout=120):
    data = json.dumps(body).encode() if body is not None else None
    req = urllib.request.Request(BASE + path, data=data, method=method, headers={"Content-Type": "application/json"})
    with urllib.request.urlopen(req, timeout=timeout) as r:
        return json.loads(r.read() or b"{}").get("value")


def _server_up():
    try:
        _call("GET", "/status", timeout=3)
        return True
    except OSError:
        return False


def ensure_appium():
    if _server_up():
        return None
    log = open(os.path.join(os.path.dirname(os.path.abspath(__file__)), "runs", "appium.log"), "a")
    proc = subprocess.Popen(["npx", "appium", "--port", str(PORT), "--base-path", "/", "--log-level", "error"],
                            cwd=_plugin_dir(), stdout=log, stderr=log)
    end = time.time() + 45
    while time.time() < end:
        if _server_up():
            return proc
        time.sleep(0.5)
    proc.kill()
    raise RuntimeError("Appium did not come up within 45 s")


class LoopDevice(Device):
    def __init__(self, serial):
        super().__init__(serial)
        os.makedirs(os.path.join(os.path.dirname(os.path.abspath(__file__)), "runs"), exist_ok=True)
        self._server = ensure_appium()
        caps = {"platformName": "Android", "appium:automationName": "UiAutomator2", "appium:udid": serial,
                "appium:autoLaunch": False, "appium:newCommandTimeout": 0}
        self.session = _call("POST", "/session", {"capabilities": {"alwaysMatch": caps}}, timeout=300)["sessionId"]

    def close(self):
        try:
            _call("DELETE", f"/session/{self.session}")
        finally:
            if self._server:
                self._server.terminate()

    def _exec(self, script, args):
        return _call("POST", f"/session/{self.session}/execute/sync", {"script": script, "args": [args]})

    def nodes(self):
        raw = _call("GET", f"/session/{self.session}/source")
        root = ET.fromstring(raw)
        out = []
        for n in root.iter():
            if "bounds" not in n.attrib:
                continue
            b = list(map(int, re.findall(r"\d+", n.get("bounds"))))
            out.append({"text": n.get("text", ""), "desc": n.get("content-desc", ""), "id": n.get("resource-id", ""),
                        "center": ((b[0] + b[2]) // 2, (b[1] + b[3]) // 2)})
        if any("isn't responding" in n["text"] for n in out):
            wait = next((n for n in out if n["text"] == "Wait"), None)
            if wait:
                self.tap_xy(*wait["center"])
                time.sleep(2)
                return self.nodes()
        return out

    def tap_xy(self, x, y):
        self._exec("mobile: clickGesture", {"x": int(x), "y": int(y)})

    def tap(self, label, exact=True, wait=2.0, last=False):
        n = self.find(label, exact, last)
        if n is None:
            raise AssertionError(f"not on screen: {label!r}")
        self.tap_xy(*n["center"])
        time.sleep(wait)

    def swipe(self, up=True):
        w, h = self.size()
        self._exec("mobile: swipeGesture", {"left": w // 4, "top": int(h * 0.25), "width": w // 2, "height": int(h * 0.5),
                                            "direction": "up" if up else "down", "percent": 0.9, "speed": 1200})
        time.sleep(1.0)

    def nudge(self, dy):
        """Drags the page by dy pixels (positive moves content up) with no fling."""
        w, h = self.size()
        y0 = h // 2 + dy // 2
        self._exec("mobile: dragGesture", {"startX": w // 2, "startY": y0, "endX": w // 2, "endY": y0 - dy, "speed": 600})
        time.sleep(0.8)

    def back(self, wait=2.0):
        _call("POST", f"/session/{self.session}/back", {})
        time.sleep(wait)

    def screenshot(self, path):
        with open(path, "wb") as f:
            f.write(base64.b64decode(_call("GET", f"/session/{self.session}/screenshot")))
