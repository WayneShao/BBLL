"""Run the optional key probe in a normal app process, with live filtered logs (no am instrument)."""
import argparse
import json
from pathlib import Path
import subprocess
import time
from apk_utils import sha256

ROOT = Path(__file__).resolve().parents[1]
parser = argparse.ArgumentParser(description=__doc__)
parser.add_argument("--serial", required=True)
parser.add_argument("--apk", required=True)
parser.add_argument("--keys", default="22,20,19,23")
parser.add_argument("--gestures", action="store_true")
parser.add_argument("--output", required=True)
args = parser.parse_args()
apk = Path(args.apk)
report = json.loads((apk.parent / "report.json").read_text())
if report["mode"] != "diagnostic" or report["output_sha256"] != sha256(apk.read_bytes()):
    raise ValueError("Expected the verified diagnostic APK and its matching report")
package = report.get("package", "com.xx.blbl")
if any(int(code) not in (19, 20, 21, 22, 23, 4) for code in args.keys.split(",")):
    raise ValueError("Probe accepts only DPAD, confirm and back")


def adb(*items):
    result = subprocess.run(["adb", "-s", args.serial, *items], capture_output=True, encoding="utf-8", errors="replace", timeout=45)
    if result.returncode: raise RuntimeError(result.stdout + result.stderr)
    return result.stdout


if adb("shell", "getprop", "ro.product.model").strip() != "ARGF20":
    raise ValueError("Selected target is not the confirmed ARGF20")
print(adb("install", "-r", str(apk)).strip(), flush=True)
output = Path(args.output)
output.parent.mkdir(parents=True, exist_ok=True)
with output.open("w", encoding="utf-8") as log:
    trace = subprocess.Popen(["adb", "-s", args.serial, "logcat", "-T", "1", "-v", "threadtime", "-s", "BBLLPlainKeyProbe:I", "BBLLRayNeoInput:D"], stdout=log, stderr=subprocess.STDOUT)
    try:
        adb("shell", "input", "keyevent", "KEYCODE_WAKEUP")
        adb("shell", "wm", "dismiss-keyguard")
        adb("shell", "am", "force-stop", package)
        print(adb("shell", "am", "start", "-W", "-n", package + "/com.xx.blbl.ui.MainActivity", "--ez", "bbll.rayneo.key_probe", "true",
                  "--ez", "bbll.rayneo.gesture_probe", str(args.gestures).lower(), "--eia", "bbll.rayneo.key_sequence", args.keys), flush=True)
        pid = adb("shell", "pidof", package).strip()
        deadline = time.monotonic() + 25
        while time.monotonic() < deadline:
            text = output.read_text(encoding="utf-8", errors="replace")
            if any("probe-complete" in line and pid in line.split() for line in text.splitlines()): break
            time.sleep(0.2)
        else: raise RuntimeError("Probe timed out; inspect filtered logs and current focused window")
        screenshot = subprocess.run(["adb", "-s", args.serial, "exec-out", "screencap", "-p"], capture_output=True, check=True).stdout
        output.with_suffix(".png").write_bytes(screenshot)
        output.with_suffix(".processes.txt").write_text(adb("shell", "dumpsys", "activity", "processes"), encoding="utf-8")
    finally:
        trace.terminate()
        trace.wait(timeout=10)
        adb("shell", "am", "force-stop", package)
print(output.read_text(encoding="utf-8", errors="replace"))
