"""Build an optional same-certificate instrumentation APK without Gradle or third-party test dependencies."""
import json
import datetime
import os
from pathlib import Path
import subprocess
import zipfile
from build import ROOT, run
from apk_utils import sha256

cfg_path = ROOT / "config/local.json"
cfg = json.loads(cfg_path.read_text()) if cfg_path.exists() else {}
java, javac = cfg.get("java", "java"), cfg.get("javac", "javac")
sdk = Path(cfg.get("sdk", "D:/Android/Sdk"))
bt = sdk / "build-tools" / cfg.get("build_tools", "35.0.1")
android = sdk / "platforms/android-35/android.jar"
out = ROOT / "_local/device-tests" / datetime.datetime.now().strftime("%Y%m%dT%H%M%S%f")
out.mkdir(parents=True, exist_ok=True)
log = out / "build.log"
classes, dex = out / "classes", out / "dex"
classes.mkdir(exist_ok=True); dex.mkdir(exist_ok=True)
run([javac, "-encoding", "UTF-8", "-source", "8", "-target", "8", "-classpath", android,
     "-d", classes, *sorted((ROOT / "tests/device").rglob("*.java"))], log)
run([java, "-cp", bt / "lib/d8.jar", "com.android.tools.r8.D8", "--release", "--min-api", "21", "--lib", android,
     "--output", dex, *sorted(classes.rglob("*.class"))], log)
unsigned = out / "unsigned.apk"
run([bt / "aapt.exe", "package", "-f", "-M", ROOT / "tests/device/AndroidManifest.xml", "-I", android, "-F", unsigned], log)
with zipfile.ZipFile(unsigned, "a") as apk:
    apk.write(dex / "classes.dex", "classes.dex", compress_type=zipfile.ZIP_DEFLATED)
aligned, signed = out / "aligned.apk", out / "BBLL-rayneo-tests.apk"
run([bt / "zipalign.exe", "-f", "4", unsigned, aligned], log)
env = os.environ.copy()
env.setdefault("BBLL_STORE_PASS", "android"); env.setdefault("BBLL_KEY_PASS", "android")
run([java, "-jar", bt / "lib/apksigner.jar", "sign", "--ks", cfg.get("keystore", ROOT / "debug.keystore"),
     "--ks-key-alias", cfg.get("key_alias", "androiddebugkey"), "--ks-pass", "env:BBLL_STORE_PASS",
     "--key-pass", "env:BBLL_KEY_PASS", "--v4-signing-enabled", "false", "--out", signed, aligned], log, env)
cert = run([java, "-jar", bt / "lib/apksigner.jar", "verify", "--print-certs", signed], log)
if json.loads((ROOT / "config/input.json").read_text())["certificate_sha256"] not in cert:
    raise ValueError("Test APK certificate mismatch")
print(signed)
print("SHA-256", sha256(signed.read_bytes()))
(ROOT / "_local/last-device-tests.txt").write_text(str(signed), encoding="utf-8")
