"""Smoke test for a fresh Android 14 emulator with a synthetic silent MP4."""
from pathlib import Path
import re
import subprocess
import time
import xml.etree.ElementTree as ET
from io import BytesIO

from PIL import Image


def adb(*args):
    return subprocess.check_output(["adb", *args], timeout=20)


def tap(label):
    dump = b""
    for _ in range(8):
        status = adb("shell", "uiautomator", "dump", "/sdcard/ui.xml")
        if b"dumped" not in status:
            time.sleep(1)
            continue
        dump = adb("exec-out", "cat", "/sdcard/ui.xml")
        if b"</hierarchy>" not in dump:
            time.sleep(1)
            continue
        tree = ET.fromstring(dump.split(b"</hierarchy>")[0] + b"</hierarchy>")
        # A cold, software-rendered emulator may show an unrelated launcher ANR.
        # Never dismiss an error in the app being tested.
        if any("Launcher isn't responding" in n.get("text", "") or
               "System UI isn't responding" in n.get("text", "") for n in tree.iter("node")):
            wait = next(n for n in tree.iter("node") if n.get("resource-id") == "android:id/aerr_wait")
            x, y, right, bottom = map(int, re.findall(r"\d+", wait.get("bounds")))
            adb("shell", "input", "tap", str((x + right) // 2), str((y + bottom) // 2))
            time.sleep(2)
            continue
        for node in tree.iter("node"):
            if label in node.get("text", ""):
                x, y, right, bottom = map(int, re.findall(r"\d+", node.get("bounds")))
                adb("shell", "input", "tap", str((x + right) // 2), str((y + bottom) // 2))
                print("Tapped", label, flush=True)
                return
        time.sleep(1)
    raise AssertionError(f"Missing control: {label}. Last screen: {dump[:10000]}")


# Install a signed update over the previous release without granting gallery access.
def version(path):
    return tuple(map(int, path.stem.split("-")[-1].split(".")))


previous, current = sorted(Path("signed").glob("Brisa-Personal-*.apk"), key=version)[-2:]
adb("install", str(previous))
adb("install", "-r", str(current))
adb("shell", "am", "start", "-W", "-n", "es.brisa.personal/es.brisa.MainActivity")
tap("Actualizaciones")
tap("Buscar actualizaciones")
adb("shell", "am", "force-stop", "es.brisa.personal")
print("Signed upgrade and update settings verified", flush=True)

# The older test client reads a same-signer debug APK instead of using the network.
debug = Path("app/build/outputs/apk/debug")
adb("install", str(debug / "probe.apk"))
adb("shell", "am", "start", "-W", "-n", "es.brisa/.MainActivity")
tap("Más tarde")
time.sleep(1)
adb("shell", "uiautomator", "dump", "/sdcard/ui.xml")
assert b"Instalar actualiz" not in adb("exec-out", "cat", "/sdcard/ui.xml")
adb("shell", "am", "force-stop", "es.brisa")
adb("shell", "am", "start", "-W", "-n", "es.brisa/.MainActivity")
tap("Instalar actualización")
for _ in range(35):
    focus = adb("shell", "dumpsys", "activity", "activities")
    if any((b"com.android.settings/" in line or b"packageinstaller/" in line)
           and b"esumedActivity" in line for line in focus.splitlines()):
        break
    time.sleep(1)
else:
    raise AssertionError("Android did not receive the verified update")
print("Postpone, relaunch and handoff to Android verified", flush=True)
adb("shell", "input", "keyevent", "KEYCODE_BACK")
adb("shell", "am", "force-stop", "es.brisa")
adb("install", "-r", "-g", str(debug / "app-debug.apk"))
adb("push", "sample.mp4", "/sdcard/Movies/Brisa.mp4")
adb("shell", "am", "broadcast", "-a", "android.intent.action.MEDIA_SCANNER_SCAN_FILE",
    "-d", "file:///sdcard/Movies/Brisa.mp4")
for _ in range(20):
    if b"Brisa.mp4" in adb("shell", "content", "query", "--uri",
                           "content://media/external/video/media", "--projection", "_display_name"):
        break
    time.sleep(1)
else:
    raise AssertionError("Video not indexed")
adb("shell", "am", "start", "-W", "-n", "es.brisa/.MainActivity")
tap("Sesión rápida")
tap("Reproducir")
# Two different decoded frames must reach the screen, even if the controls are visible.
seen = set()
for _ in range(30):
    image = Image.open(BytesIO(adb("exec-out", "screencap", "-p"))).convert("RGB")
    red, green, blue = image.getpixel((image.width // 3, image.height // 2))
    if red > blue + 60:
        seen.add("red")
    if blue > red + 60:
        seen.add("blue")
    if len(seen) == 2:
        break
    time.sleep(0.35)
assert len(seen) == 2, f"Expected both video colors, got {seen}"
print("Both video frames rendered")
tap("Volver a la revisión")
tap("Reproducir")
time.sleep(1)
adb("shell", "input", "keyevent", "KEYCODE_BACK")
tap("Conservar")
tap("Deshacer")
tap("Reproducir")
