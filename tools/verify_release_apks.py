#!/usr/bin/env python3
"""Verify release APKs for TV and RayNeo X3 Pro (CI and local gate).

Checks:
- Source tree hygiene (optional --check-source-tree): no committed binary artifacts.
- Package identity & badging for both flavours (com.xx.blbl vs com.wayneshao.bbll).
- TV safety: zero RayNeo/stereo markers in DEX, single-screen match_parent
  activity_main and video container layouts.
- RayNeo boundary: MainStereoRenderer and RayNeoRuntime survive in DEX.
- R8 / resource-shrinking survival: protobuf Dm fields, AkDanmaku ECS
  constructors, SerializableCookie methods, all layout-referenced custom views,
  all manifest components, and dynamically/feature-referenced resources.
"""
from __future__ import annotations

import argparse
import hashlib
import json
import os
from pathlib import Path
import re
import subprocess
import sys
import tempfile
import zipfile


FORBIDDEN_BINARY_SUFFIXES = (
    ".apk",
    ".aab",
    ".dex",
    ".smali",
    ".jar",
    ".so",
    ".class",
    ".keystore",
    ".jks",
    ".p12",
)

EYE_CLASS_PREFIXES = (
    "Lcom/xx/blbl/x3/",
    "Lcom/xx/blbl/rayneo/",
)

EYE_CLASS_TEXT = (
    "mirrorlayout",
    "rayneomirrorhelper",
    "bridgegattserver",
    "bridgecommandserver",
)

EYE_STRING_MARKERS = (
    "MirrorLayout",
    "RayneoMirrorHelper",
    "BridgeGattServer",
    "BridgeCommandServer",
    "copyLeftEye",
    "requestPixelCopy",
    "drawTextureView",
    "leftEye",
    "rightEye",
    "dualEye",
)

EYE_ROOT_TEXT = ("mirrorlayout", "rayneo", "com.xx.blbl.x3")

TV_VIDEO_CONTAINERS = {
    "fragment_video_player": ("FrameLayout", "com.xx.blbl.ui.view.exoplayer.MyPlayerView"),
    "my_exo_styled_player_view": ("androidx.media3.ui.AspectRatioFrameLayout",),
}

REQUIRED_RESOURCES = (
    "id/container_about",
    "id/exo_shutter",
    "layout/activity_main",
    "layout/fragment_video_player",
    "layout/my_exo_styled_player_view",
    "layout/fragment_settings",
    "string/reload_current_quality",
    "string/playback_diagnostics",
    "string/subtitle_appearance_menu",
    "string/danmaku_display_options_menu",
    "xml/update_paths",
)


def exe_name(base: str) -> str:
    return f"{base}.exe" if os.name == "nt" else base


def find_build_tools(explicit: str | None) -> Path:
    if explicit:
        bt = Path(explicit)
        if (bt / exe_name("aapt2")).is_file() and (bt / exe_name("dexdump")).is_file():
            return bt
        raise SystemExit(f"Build tools missing aapt2/dexdump in {bt}")

    sdk_env = os.environ.get("ANDROID_HOME") or os.environ.get("ANDROID_SDK_ROOT")
    if not sdk_env:
        raise SystemExit("ANDROID_HOME / ANDROID_SDK_ROOT is not set and --build-tools was omitted")

    bt_root = Path(sdk_env) / "build-tools"
    if not bt_root.is_dir():
        raise SystemExit(f"Android build-tools directory not found: {bt_root}")

    candidates = [
        p for p in bt_root.iterdir()
        if p.is_dir() and (p / exe_name("aapt2")).is_file() and (p / exe_name("dexdump")).is_file()
    ]
    if not candidates:
        raise SystemExit(f"No build-tools with aapt2 + dexdump under {bt_root}")

    def sort_key(path: Path) -> tuple[int, tuple[int, ...], str]:
        parts = tuple(int(x) for x in re.findall(r"\d+", path.name))
        is_35 = 1 if parts and parts[0] == 35 else 0
        return (is_35, parts, path.name)

    return max(candidates, key=sort_key)


def run_text(cmd: list[str]) -> str:
    return subprocess.check_output(cmd, encoding="utf-8", errors="replace")


def sha256_file(path: Path) -> str:
    h = hashlib.sha256()
    with path.open("rb") as fh:
        for chunk in iter(lambda: fh.read(1 << 20), b""):
            h.update(chunk)
    return h.hexdigest()


def check_source_tree(repo_root: Path) -> list[str]:
    out = run_text(["git", "-C", str(repo_root), "ls-files"])
    bad = [
        line.strip()
        for line in out.splitlines()
        if line.strip().lower().endswith(FORBIDDEN_BINARY_SUFFIXES)
    ]
    return [f"forbidden tracked binary artifact: {path}" for path in bad]


def parse_layout_files(res_dump: str) -> dict[str, list[str]]:
    layouts: dict[str, list[str]] = {}
    cur_res = None
    for line in res_dump.splitlines():
        m = re.match(r"^\s*resource 0x[\da-f]+ (\S+)", line)
        if m:
            cur_res = m.group(1)
        elif cur_res and cur_res.startswith("layout/"):
            fm = re.search(r"\(file\) (res/\S+) type=XML", line)
            if fm:
                name = cur_res[len("layout/"):]
                layouts.setdefault(name, []).append(fm.group(1))
    return layouts


def check_tv_layouts(aapt2: Path, apk: Path, layout_map: dict[str, list[str]]) -> list[str]:
    problems: list[str] = []

    main_paths = sorted(set(layout_map.get("activity_main", [])))
    if not main_paths:
        problems.append("tv: missing packaged layout/activity_main")
    for lp in main_paths:
        tree = run_text([str(aapt2), "dump", "xmltree", "--file", lp, str(apk)])
        root_tag = None
        root_attrs: dict[str, str] = {}
        for line in tree.splitlines():
            em = re.match(r"^\s*E:\s*(\S+)", line)
            if em:
                if root_tag is None:
                    root_tag = em.group(1)
                else:
                    break
            elif root_tag is not None:
                am = re.search(r":layout_(width|height)\([^)]*\)=([^\s]+)", line)
                if am:
                    root_attrs[am.group(1)] = am.group(2)
        if not root_tag:
            problems.append(f"tv: empty root element in {lp}")
            continue
        if any(token in root_tag.lower() for token in EYE_ROOT_TEXT):
            problems.append(f"tv: stereo root element {root_tag} in {lp}")
        if root_attrs.get("width") != "-1" or root_attrs.get("height") != "-1":
            problems.append(f"tv: {lp} root does not use match_parent ({root_attrs})")

    for name, expected_tags in TV_VIDEO_CONTAINERS.items():
        paths = sorted(set(layout_map.get(name, [])))
        if not paths:
            problems.append(f"tv: missing packaged layout/{name}")
            continue
        for lp in paths:
            tree = run_text([str(aapt2), "dump", "xmltree", "--file", lp, str(apk)])
            nodes: dict[str, list[dict[str, str]]] = {}
            cur_node = None
            for line in tree.splitlines():
                em = re.match(r"^\s*E:\s*(\S+)", line)
                if em:
                    cur_node = em.group(1)
                    if cur_node in expected_tags:
                        nodes.setdefault(cur_node, []).append({})
                elif cur_node in expected_tags:
                    am = re.search(r":layout_(width|height)\([^)]*\)=([^\s]+)", line)
                    if am:
                        nodes[cur_node][-1][am.group(1)] = am.group(2)
            for tag in expected_tags:
                if nodes.get(tag) != [{"width": "-1", "height": "-1"}]:
                    problems.append(f"tv: {name} ({lp}) {tag} dims={nodes.get(tag)}")

    return problems


def parse_badging_metadata(badging: str, expected_pkg: str) -> tuple[dict[str, object] | None, list[str]]:
    problems: list[str] = []
    pkg_line = next((l for l in badging.splitlines() if l.startswith("package:")), "")
    if f"name='{expected_pkg}'" not in pkg_line:
        problems.append(f"expected package {expected_pkg}, got: {pkg_line}")
    vc_match = re.search(r"versionCode='(\d+)'", pkg_line)
    vn_match = re.search(r"versionName='([^']+)'", pkg_line)
    if not vc_match or not vn_match:
        problems.append(f"missing version metadata in badging: {pkg_line}")
    sdk_match = re.search(r"^(?:minSdkVersion|sdkVersion):'(\d+)'", badging, re.M)
    if not sdk_match:
        problems.append("missing sdkVersion in badging")
    label_match = re.search(r"^application-label:'([^']*)'", badging, re.M)
    if not label_match or label_match.group(1) != "BBLL":
        problems.append(f"unexpected application-label in badging: {label_match.group(1) if label_match else None!r}")
    if problems:
        return None, problems
    return {
        "packageName": expected_pkg,
        "versionName": vn_match.group(1),
        "versionCode": int(vc_match.group(1)),
        "minSdk": int(sdk_match.group(1)),
    }, []


def check_update_manifest(manifest_tree: str, flavor: str, expected_pkg: str) -> list[str]:
    problems: list[str] = []
    expected_authority = f"{expected_pkg}.updates"
    found_variant = None
    found_mercury_app = None
    found_provider_authority = None

    cur_tag = None
    cur_meta_name = None
    cur_provider_name = None
    for line in manifest_tree.splitlines():
        em = re.match(r"^\s*E:\s*(\S+)", line)
        if em:
            cur_tag = em.group(1)
            cur_meta_name = None
            cur_provider_name = None
            continue
        if cur_tag == "meta-data":
            nm = re.search(r'android:name\(0x[0-9a-f]+\)="([^"]+)"', line)
            if nm:
                cur_meta_name = nm.group(1)
            vm_str = re.search(r'android:value\(0x[0-9a-f]+\)="([^"]+)"', line)
            vm_raw = re.search(r'android:value\(0x[0-9a-f]+\)=([^\s]+)', line)
            if vm_str and cur_meta_name == "com.xx.blbl.update.variant":
                found_variant = vm_str.group(1)
            if cur_meta_name == "com.rayneo.mercury.app" and (vm_str or vm_raw):
                val = vm_str.group(1) if vm_str else vm_raw.group(1)
                found_mercury_app = val.lower() in ("true", "(type", "0xffffffff") or "0xffffffff" in line.lower()
        elif cur_tag == "provider":
            nm = re.search(r'android:name\(0x[0-9a-f]+\)="([^"]+)"', line)
            if nm:
                cur_provider_name = nm.group(1)
            am = re.search(r'android:authorities\(0x[0-9a-f]+\)="([^"]+)"', line)
            if am and cur_provider_name == "androidx.core.content.FileProvider":
                found_provider_authority = am.group(1)

    if found_variant != flavor:
        problems.append(
            f"{flavor}: manifest meta-data com.xx.blbl.update.variant={found_variant!r}, expected {flavor!r}"
        )
    if flavor == "rayneo":
        if found_mercury_app is not True:
            problems.append(
                f"rayneo: missing manifest meta-data com.rayneo.mercury.app=true (got {found_mercury_app!r})"
            )
    else:
        if found_mercury_app is not None:
            problems.append(
                f"tv: forbidden manifest meta-data com.rayneo.mercury.app present ({found_mercury_app!r})"
            )
    if found_provider_authority != expected_authority:
        problems.append(
            f"{flavor}: FileProvider authorities={found_provider_authority!r}, expected {expected_authority!r}"
        )
    return problems


def audit_apk(
    flavor: str,
    expected_pkg: str,
    apk: Path,
    aapt2: Path,
    dexdump: Path,
    metadata_out: dict[str, dict[str, object]] | None = None,
) -> list[str]:
    problems: list[str] = []
    if not apk.is_file():
        return [f"{flavor}: APK not found: {apk}"]

    badging = run_text([str(aapt2), "dump", "badging", str(apk)])
    meta, meta_problems = parse_badging_metadata(badging, expected_pkg)
    problems.extend(f"{flavor}: {p}" for p in meta_problems)
    if meta is not None and metadata_out is not None:
        metadata_out[flavor] = meta

    dump_parts: list[str] = []
    eye_string_hits: set[str] = set()
    with tempfile.TemporaryDirectory() as tmp, zipfile.ZipFile(apk) as zf:
        dex_names = sorted(n for n in zf.namelist() if n.endswith(".dex"))
        if not dex_names:
            return [f"{flavor}: APK contains no DEX files"]
        for name in dex_names:
            raw = zf.read(name)
            for marker in EYE_STRING_MARKERS:
                if marker.encode("utf-8") in raw:
                    eye_string_hits.add(marker)
            dex_path = Path(tmp) / name
            dex_path.write_bytes(raw)
            dump_parts.append(run_text([str(dexdump), "-f", "-h", str(dex_path)]))

    classes: dict[str, list[str]] = {}
    cur = None
    for line in "\n".join(dump_parts).splitlines():
        m = re.match(r"\s*Class descriptor\s*:\s*'([^']+)'", line)
        if m:
            cur = m.group(1)
            classes[cur] = []
        elif cur is not None:
            classes[cur].append(line)

    def block(desc: str) -> str:
        return "\n".join(classes.get(desc, ()))

    eye_class_hits = sorted(
        desc for desc in classes
        if any(desc.startswith(p) for p in EYE_CLASS_PREFIXES)
        or any(tok in desc.lower() for tok in EYE_CLASS_TEXT)
    )
    all_eye_hits = sorted(set(eye_class_hits) | eye_string_hits)

    if flavor == "tv":
        if all_eye_hits:
            problems.append(f"tv: stereo markers leaked into TV APK: {all_eye_hits[:10]}")
    else:
        for req in (
            "Lcom/xx/blbl/rayneo/MainStereoRenderer;",
            "Lcom/xx/blbl/rayneo/RayNeoRuntime;",
        ):
            if req not in classes:
                problems.append(f"rayneo: missing stereo class {req}")

    # 1. Protobuf Dm reflection fields
    proto_checks = {
        "Lcom/xx/blbl/model/proto/Dm$DmSegMobileReply;": ("elems_",),
        "Lcom/xx/blbl/model/proto/Dm$DanmakuElem;": (
            "progress_", "content_", "mode_", "color_", "fontsize_", "weight_",
        ),
    }
    for desc, fields in proto_checks.items():
        text = block(desc)
        if not text:
            problems.append(f"{flavor}: missing proto class {desc}")
        else:
            for field in fields:
                if f"'{field}'" not in text:
                    problems.append(f"{flavor}: missing proto field {desc}#{field}")

    # 2. AkDanmaku ECS constructors
    for desc in (
        "Lcom/kuaishou/akdanmaku/ecs/system/DanmakuSystem;",
        "Lcom/kuaishou/akdanmaku/ecs/system/DataSystem;",
        "Lcom/kuaishou/akdanmaku/ecs/system/layout/LayoutSystem;",
        "Lcom/kuaishou/akdanmaku/ecs/system/ActionSystem;",
        "Lcom/kuaishou/akdanmaku/ecs/system/RenderSystem;",
    ):
        if "(Lcom/kuaishou/akdanmaku/ecs/DanmakuContext;)V" not in block(desc):
            problems.append(f"{flavor}: missing AkDanmaku system ctor {desc}")

    for desc in (
        "Lcom/kuaishou/akdanmaku/ecs/component/FilterResultComponent;",
        "Lcom/kuaishou/akdanmaku/ecs/component/ItemDataComponent;",
        "Lcom/kuaishou/akdanmaku/ecs/component/LayoutComponent;",
        "Lcom/kuaishou/akdanmaku/ecs/component/action/ActionComponent;",
    ):
        text = block(desc)
        if not text or "'<init>'" not in text or "()V" not in text:
            problems.append(f"{flavor}: missing AkDanmaku component ctor {desc}")

    # 3. Persisted login cookies
    sc_text = block("Lcom/franmontiel/persistentcookiejar/persistence/SerializableCookie;")
    for token in ("'serialVersionUID'", "'readObject'", "'writeObject'"):
        if token not in sc_text:
            problems.append(f"{flavor}: missing SerializableCookie member {token}")

    # 4. Layout-referenced custom views + MyPlayerControlView
    res_dump = run_text([str(aapt2), "dump", "resources", str(apk)])
    layout_map = parse_layout_files(res_dump)
    all_layout_paths = sorted({p for paths in layout_map.values() for p in paths})
    xml_views: set[str] = set()
    for lp in all_layout_paths:
        tree = run_text([str(aapt2), "dump", "xmltree", "--file", lp, str(apk)])
        for tag in re.findall(r"^\s*E:\s*(com\.xx\.blbl\.\S+)", tree, re.M):
            xml_views.add(tag)
    for cname in sorted(xml_views):
        desc = "L" + cname.replace(".", "/") + ";"
        if "(Landroid/content/Context;Landroid/util/AttributeSet;)V" not in block(desc):
            problems.append(f"{flavor}: missing XML view ctor {cname}")
    if "Lcom/xx/blbl/ui/view/exoplayer/MyPlayerControlView;" not in classes:
        problems.append(f"{flavor}: missing MyPlayerControlView")

    if flavor == "tv":
        problems.extend(check_tv_layouts(aapt2, apk, layout_map))

    # 5. Manifest components
    manifest_tree = run_text([str(aapt2), "dump", "xmltree", "--file", "AndroidManifest.xml", str(apk)])
    comp_tags = {"application", "activity", "activity-alias", "service", "receiver", "provider"}
    cur_tag = None
    manifest_comps: list[str] = []
    for line in manifest_tree.splitlines():
        em = re.match(r"^\s*E:\s*(\S+)", line)
        if em:
            cur_tag = em.group(1)
        elif cur_tag in comp_tags:
            nm = re.search(r'android:name\(0x[0-9a-f]+\)="([^"]+)"', line)
            if nm and cur_tag != "activity-alias":
                manifest_comps.append(nm.group(1))
    for cname in manifest_comps:
        desc = "L" + cname.replace(".", "/") + ";"
        if desc not in classes:
            problems.append(f"{flavor}: missing manifest component {cname}")

    problems.extend(check_update_manifest(manifest_tree, flavor, expected_pkg))

    # 6. Key resources
    for rname in REQUIRED_RESOURCES:
        if rname not in res_dump:
            problems.append(f"{flavor}: missing shrunk resource {rname}")

    digest = sha256_file(apk)
    size = apk.stat().st_size
    print(
        f"[{flavor}] {apk.name} ({size:,} B) sha256={digest} "
        f"dex_classes={len(classes)} manifest_comps={len(manifest_comps)} "
        f"xml_views={len(xml_views)} eye_markers={len(all_eye_hits)} "
        f"problems={len(problems)}"
    )
    return problems


def resolve_apk(explicit: str | None, default_dir: Path) -> Path:
    if explicit:
        return Path(explicit)
    apks = sorted(default_dir.glob("*.apk"))
    if len(apks) != 1:
        raise SystemExit(f"Expected 1 APK in {default_dir}, found {len(apks)}: {[p.name for p in apks]}")
    return apks[0]


def main() -> int:
    parser = argparse.ArgumentParser(description="Verify TV and RayNeo release APKs.")
    parser.add_argument("--repo", default=".", help="Repository root directory")
    parser.add_argument("--tv-apk", help="Path to TV release APK")
    parser.add_argument("--rayneo-apk", help="Path to RayNeo release APK")
    parser.add_argument("--build-tools", help="Android SDK build-tools directory containing aapt2 and dexdump")
    parser.add_argument("--check-source-tree", action="store_true", help="Fail if binary artifacts are tracked in git")
    parser.add_argument("--write-checksums", help="Write SHA256SUMS file for verified APKs")
    parser.add_argument("--write-update-metadata", help="Write <!-- bbll-update ... --> release metadata comment")
    args = parser.parse_args()

    repo_root = Path(args.repo).resolve()
    bt = find_build_tools(args.build_tools)
    aapt2 = bt / exe_name("aapt2")
    dexdump = bt / exe_name("dexdump")

    tv_apk = resolve_apk(args.tv_apk, repo_root / "app/build/outputs/apk/tv/release")
    rayneo_apk = resolve_apk(args.rayneo_apk, repo_root / "app/build/outputs/apk/rayneo/release")

    problems: list[str] = []
    variant_metadata: dict[str, dict[str, object]] = {}
    if args.check_source_tree:
        problems.extend(check_source_tree(repo_root))
    problems.extend(audit_apk("tv", "com.xx.blbl", tv_apk, aapt2, dexdump, variant_metadata))
    problems.extend(audit_apk("rayneo", "com.wayneshao.bbll", rayneo_apk, aapt2, dexdump, variant_metadata))

    if problems:
        for item in problems:
            print(f"FAIL: {item}", file=sys.stderr)
        return 1

    if args.write_checksums:
        out = Path(args.write_checksums)
        out.parent.mkdir(parents=True, exist_ok=True)
        lines = [
            f"{sha256_file(tv_apk)}  {tv_apk.name}",
            f"{sha256_file(rayneo_apk)}  {rayneo_apk.name}",
        ]
        out.write_text("\n".join(lines) + "\n", encoding="utf-8")

    if args.write_update_metadata:
        payload = {"schema": 1, "variants": {"tv": variant_metadata["tv"], "rayneo": variant_metadata["rayneo"]}}
        comment = f"<!-- bbll-update {json.dumps(payload, separators=(',', ':'))} -->"
        out = Path(args.write_update_metadata)
        out.parent.mkdir(parents=True, exist_ok=True)
        out.write_text(comment + "\n", encoding="utf-8")

    print("ALL RELEASE APK CHECKS PASSED")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
