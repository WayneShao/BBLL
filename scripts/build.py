"""Rebuild BBLL from the pinned local APK, applying guarded DEX and package-identity patches."""
import argparse
import datetime
import importlib.util
import json
import os
from pathlib import Path
import re
import shutil
import subprocess
import struct
import sys
import zipfile

from apk_utils import compare_entries, inspect_entries, replace_dex, sha256

ROOT = Path(__file__).resolve().parents[1]


def run(args, log, env=None):
    result = subprocess.run([str(a) for a in args], capture_output=True, encoding="utf-8", errors="replace", env=env)
    with log.open("a", encoding="utf-8") as out:
        out.write(result.stdout + result.stderr + "\n")
    if result.returncode:
        raise RuntimeError(f"{Path(str(args[0])).name} failed ({result.returncode}); see {log}\n{result.stdout[-2000:]}{result.stderr[-2000:]}")
    return result.stdout + result.stderr


def build(args):
    source_files = [ROOT / "config/input.json", ROOT / "config/output.json", *sorted((ROOT / "src").rglob("*.java")),
                    *sorted((ROOT / "patches").glob("*.py")), *sorted((ROOT / "scripts").glob("*.py"))]
    source_hashes = {p.relative_to(ROOT).as_posix(): sha256(p.read_bytes()) for p in source_files}
    pin = json.loads((ROOT / "config/input.json").read_text(encoding="utf-8"))
    output_package = json.loads((ROOT / "config/output.json").read_text(encoding="utf-8"))["package"]
    if args.noop: output_package = pin["package"]
    local = ROOT / "config/local.json"
    cfg = json.loads(local.read_text()) if local.exists() else {}
    java = cfg.get("java", "java")
    javac = cfg.get("javac", "javac")
    apktool = Path(cfg.get("apktool", "C:/Tools/apktool.jar"))
    baksmali = Path(cfg.get("baksmali", "C:/Tools/baksmali.jar"))
    sdk = Path(cfg.get("sdk", "D:/Android/Sdk"))
    bt = sdk / "build-tools" / cfg.get("build_tools", "35.0.1")
    android = sdk / "platforms" / "android-35" / "android.jar"
    key = Path(cfg.get("keystore", str(ROOT / "debug.keystore")))
    base = Path(args.input or ROOT / pin["file"]).resolve()
    if sha256(base.read_bytes()) != pin["sha256"]:
        raise ValueError("Input APK hash mismatch; identify the new version and revalidate patch entries first")
    entries, input_classes = inspect_entries(base)
    if {name for name in entries if re.fullmatch(r"classes(?:[2-9]|[1-9][0-9]+)?\.dex", name)} != set(pin["dex_sha256"]):
        raise ValueError("Input DEX distribution changed; reassign helper space before patching")
    for name, digest in pin["dex_sha256"].items():
        if entries[name]["sha256"] != digest:
            raise ValueError(f"Input DEX mismatch: {name}")
    mode = "noop" if args.noop else "diagnostic" if args.diagnostic_keys else "patched"
    job = ROOT / "_local/build" / (datetime.datetime.now().strftime("%Y%m%dT%H%M%S%f") + "-" + mode)
    job.mkdir(parents=True)
    log = job / "build.log"
    signature = run([java, "-jar", bt / "lib/apksigner.jar", "verify", "--verbose", "--print-certs", base], log)
    if pin["certificate_sha256"] not in signature:
        raise ValueError("Input certificate mismatch")
    tool_version = run([java, "-jar", apktool, "--version"], log).strip()
    if tool_version != "2.10.0":
        raise ValueError("This patch set is validated with apktool 2.10.0; revalidate tool changes")
    tree = job / "tree"
    # Never decode over the existing user-maintained apktool_out tree.
    run([java, "-jar", apktool, "d", "-r", base, "-o", tree], log)
    patch_report = {"changed_dex": [], "edits": []}
    if not args.noop:
        spec = importlib.util.spec_from_file_location("bbll_patches", ROOT / "patches/apply.py")
        patches = importlib.util.module_from_spec(spec)
        spec.loader.exec_module(patches)
        patch_report = patches.apply(tree)
        sources = sorted((ROOT / "src/main/java").rglob("*.java"))
        if args.diagnostic_keys:
            sources += sorted((ROOT / "tests/diagnostic").rglob("*.java"))
            main_file = tree / "smali/com/xx/blbl/ui/MainActivity.smali"
            changed = patches.entry(main_file.read_text(encoding="utf-8"), "onResume()V",
                "    invoke-static {p0}, Lcom/xx/blbl/rayneo/PlainKeyProbe;->run(Landroid/app/Activity;)V")
            main_file.write_text(changed, encoding="utf-8", newline="")
            patch_report["diagnostic_only"] = True
        if sources:
            classes = job / "helper-classes"
            classes.mkdir()
            stubs = sorted((ROOT / "src/compile-stubs").rglob("*.java"))
            run([javac, "-encoding", "UTF-8", "-source", "8", "-target", "8", "-bootclasspath", android,
                 "-d", classes, *stubs, *sources], log)
            # Compile stubs resolve existing app classes; never put them into the APK.
            for p in (ROOT / "src/compile-stubs").rglob("*.java"):
                (classes / p.relative_to(ROOT / "src/compile-stubs").with_suffix(".class")).unlink()
            dex_dir = job / "helper-dex"
            dex_dir.mkdir()
            run([java, "-cp", bt / "lib/d8.jar", "com.android.tools.r8.D8", "--release", "--min-api", pin["min_sdk"],
                 "--lib", android, "--output", dex_dir, *sorted(classes.rglob("*.class"))], log)
            if sorted(p.name for p in dex_dir.glob("*.dex")) != ["classes.dex"]:
                raise ValueError("Unexpected helper DEX distribution")
            generated = job / "helper-smali"
            run([java, "-jar", baksmali, "d", dex_dir / "classes.dex", "-o", generated], log)
            for source in generated.rglob("*.smali"):
                relative = source.relative_to(generated)
                if any((d / relative).exists() for d in tree.glob("smali*")):
                    raise ValueError(f"Duplicate helper class: {relative}")
                target = tree / "smali_classes3" / relative
                target.parent.mkdir(parents=True, exist_ok=True)
                shutil.copyfile(source, target)
    rebuilt = job / "rebuilt.apk"
    run([java, "-jar", apktool, "b", tree, "-o", rebuilt], log)
    # Fail before delivery if reconstruction changed resources, assets, Manifest or entry sets.
    compare_entries(base, rebuilt, patch_report["changed_dex"])
    replacements = {}
    with zipfile.ZipFile(base) as original, zipfile.ZipFile(rebuilt) as modified:
        for name in pin["dex_sha256"]:
            data = modified.read(name)
            if data != original.read(name):
                if name not in patch_report["changed_dex"]:
                    raise ValueError(f"Undeclared DEX change: {name}")
                replacements[name] = data
    allowed_entries = list(patch_report["changed_dex"])
    if output_package != pin["package"]:
        spec = importlib.util.spec_from_file_location("package_identity", ROOT / "patches/package_identity.py")
        identity = importlib.util.module_from_spec(spec); spec.loader.exec_module(identity)
        with zipfile.ZipFile(base) as original:
            replacements["AndroidManifest.xml"] = identity.manifest_identity(original.read("AndroidManifest.xml"), pin["package"], output_package)
            replacements["resources.arsc"] = identity.resource_identity(original.read("resources.arsc"), pin["package"], output_package)
        allowed_entries += ["AndroidManifest.xml", "resources.arsc"]
        patch_report["manifest"] = ["package", "permission/uses-permission: DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION", "provider authorities: androidx-startup, firebaseinitprovider"]
        patch_report["resources"] = ["resources.arsc: package name only; resource IDs and payloads retained"]
        patch_report["package_identity"] = {"from": pin["package"], "to": output_package, "class_namespace": pin["package"]}
    unsigned, aligned = job / "unsigned.apk", job / "aligned.apk"
    replace_dex(base, unsigned, replacements)
    run([bt / "zipalign.exe", "-P", "16", "-f", "4", unsigned, aligned], log)
    output = job / f"BBLL-rayneo-{mode}-signed.apk"
    env = os.environ.copy()
    env.setdefault("BBLL_STORE_PASS", "android")
    env.setdefault("BBLL_KEY_PASS", "android")
    run([java, "-jar", bt / "lib/apksigner.jar", "sign", "--ks", key,
         "--ks-key-alias", cfg.get("key_alias", "androiddebugkey"), "--ks-pass", "env:BBLL_STORE_PASS",
         "--key-pass", "env:BBLL_KEY_PASS", "--v4-signing-enabled", "false", "--out", output, aligned], log, env)
    verified = run([java, "-jar", bt / "lib/apksigner.jar", "verify", "--verbose", "--print-certs", output], log)
    if pin["certificate_sha256"] not in verified:
        raise ValueError("Output signing key is incompatible with the baseline")
    run([bt / "zipalign.exe", "-c", "-P", "16", "4", output], log)
    badging = run([bt / "aapt.exe", "dump", "badging", output], log)
    if f"name='{output_package}' versionCode='{pin['version_code']}' versionName='{pin['version_name']}'" not in badging:
        raise ValueError("Output APK identity mismatch")
    labels = [s for s in badging.splitlines() if s.startswith("application-label")]
    if not labels or any(not s.endswith(":'BBLL'") for s in labels):
        raise ValueError("Original BBLL application label changed")
    if not any(s.startswith("launchable-activity:") and "label='BBLL'" in s for s in badging.splitlines()):
        raise ValueError("Original launcher label changed")
    comparison = compare_entries(base, output, allowed_entries)
    _, output_classes = inspect_entries(output)
    if set(input_classes) - set(output_classes):
        raise ValueError("Original business classes missing from output")
    if any(not name.startswith("Lcom/xx/blbl/rayneo/") for name in set(output_classes) - set(input_classes)):
        raise ValueError("Unexpected injected class outside adaptation namespace")
    dex_summary = {}
    with zipfile.ZipFile(output) as archive:
        for name in pin["dex_sha256"]:
            data = archive.read(name)
            fields, methods, classes_count = [struct.unpack_from("<I", data, pos)[0] for pos in (80, 88, 96)]
            if methods > 65536 or fields > 65536:
                raise ValueError("DEX reference limit exceeded: " + name)
            dex_summary[name] = {"fields": fields, "methods": methods, "classes": classes_count, "sha256": sha256(data)}
    if any(sha256((ROOT / name).read_bytes()) != digest for name, digest in source_hashes.items()):
        raise ValueError("Maintenance source changed during build; rerun against a stable source snapshot")
    report = {"source_sha256": source_hashes, "mode": mode, "input_sha256": pin["sha256"], "output_sha256": sha256(output.read_bytes()),
              "apk": str(output), "package": output_package, "certificate_sha256": pin["certificate_sha256"],
              "badging": [s for s in badging.splitlines() if s.startswith(("package:", "sdkVersion:", "targetSdkVersion:", "native-code:", "application-debuggable", "application-label:", "launchable-activity:"))],
              "dex": dex_summary,
              "patches": patch_report, "comparison": comparison,
              "tools": {str(p.name): sha256(p.read_bytes()) for p in [apktool, baksmali, android, bt / "lib/apksigner.jar", bt / "lib/d8.jar", bt / "zipalign.exe"]}}
    (job / "report.json").write_text(json.dumps(report, indent=2), encoding="utf-8")
    (ROOT / f"_local/last-{mode}.txt").write_text(str(job), encoding="utf-8")
    print(json.dumps({k: report[k] for k in ["mode", "apk", "output_sha256"]}, indent=2))
    print("Changed entries:", comparison["changed_entries"])
    return output


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--input", help="Local input APK (must match config/input.json)")
    parser.add_argument("--noop", action="store_true", help="Prove decode/reassemble/repackage/sign without applying any patch")
    parser.add_argument("--diagnostic-keys", action="store_true", help="Include ordinary-process key injection probe; not a delivery build")
    try:
        build(parser.parse_args())
    except Exception as error:
        print(f"BUILD FAILED: {error}", file=sys.stderr)
        sys.exit(1)
