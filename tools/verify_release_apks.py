#!/usr/bin/env python3
"""Verify release APKs for TV, RayNeo X3 Pro and PICO Space Pro (CI and local gate).

Checks:
- Source tree hygiene (optional --check-source-tree): no committed binary
  artifacts and strict presentation isolation between the three variants.
- Package identity & badging for all flavours
  (com.xx.blbl / com.wayneshao.bbll / com.wayneshao.bbll.pico).
- TV safety: zero RayNeo/stereo and zero PICO markers in DEX, single-screen
  match_parent activity_main and video container layouts.
- RayNeo boundary: MainStereoRenderer and RayNeoRuntime survive in DEX and no
  PICO class or manifest marker leaks in.
- PICO boundary: PicoRuntime plus com.pico.spatial classes survive, no RayNeo
  stereo class or manifest marker leaks in, minSdk is exactly 35, the main
  layout is a plain single-screen ConstraintLayout, and the manifest declares
  pico.spatial.isspatial=true.
- Version parity: all built variants share versionCode/versionName.
- R8 / resource-shrinking survival: protobuf Dm fields, AkDanmaku ECS
  constructors, SerializableCookie methods, all layout-referenced custom views,
  all manifest components, and dynamically/feature-referenced resources.

`--pico` (alias `--pico-apk`) is optional so old callers that only pass TV and
RayNeo keep working; CI and Release always pass all three variants.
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

# PICO Space Pro presentation markers.  These only belong to the third variant;
# their absence from TV/RayNeo is part of the cross-variant isolation gate.
PICO_MARKERS = (
    "Lcom/pico/spatial/",
    "Lcom/xx/blbl/pico/",
)

PICO_STRING_MARKERS = (
    "com.pico.spatial",
    "com/xx/blbl/pico",
    "pico.spatial.isspatial",
)

PICO_SPATIAL_PREFIX = "Lcom/pico/spatial/"

PICO_REQUIRED_CLASSES = ("Lcom/xx/blbl/pico/PicoRuntime;",)

PICO_MANIFEST_METADATA = "pico.spatial.isspatial"
PICO_WINDOW_CONTAINER_METADATA = "pico.spatial.windowcontainer.id"

RAYNEO_REQUIRED_CLASSES = (
    "Lcom/xx/blbl/rayneo/MainStereoRenderer;",
    "Lcom/xx/blbl/rayneo/RayNeoRuntime;",
)

VARIANT_ORDER = ("tv", "rayneo", "pico")

VARIANT_PACKAGES = {
    "tv": "com.xx.blbl",
    "rayneo": "com.wayneshao.bbll",
    "pico": "com.wayneshao.bbll.pico",
}

VARIANT_ASSETS = {
    "tv": "BBLL-tv-release.apk",
    "rayneo": "BBLL-rayneo-release.apk",
    "pico": "BBLL-pico-release.apk",
}

VARIANT_MIN_SDK = {"tv": 21, "rayneo": 21, "pico": 35}

PICO_SOURCE_TOKENS = ("com.pico.spatial", "com.xx.blbl.pico")

RAYNEO_SOURCE_TOKENS = (
    "com.xx.blbl.rayneo",
    "com.rayneo.",
    "MirrorLayout",
    "RayNeoX3",
)

SOURCE_TEXT_SUFFIXES = (".java", ".kt", ".kts", ".xml", ".pro")

PICO_IMPORT_RE = re.compile(
    r"^\s*import\s+(?:static\s+)?(com\.pico\.spatial\.|com\.xx\.blbl\.pico\.)",
    re.M,
)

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


def iter_text_sources(root: Path):
    if not root.is_dir():
        return
    for path in sorted(root.rglob("*")):
        if path.is_file() and path.suffix.lower() in SOURCE_TEXT_SUFFIXES:
            yield path


def find_token_hits(root: Path, repo_root: Path, tokens: tuple[str, ...]) -> list[tuple[str, str]]:
    hits: list[tuple[str, str]] = []
    for path in iter_text_sources(root):
        text = path.read_text(encoding="utf-8", errors="replace")
        rel = path.relative_to(repo_root).as_posix()
        for token in tokens:
            if token in text:
                hits.append((rel, token))
    return sorted(set(hits))


def find_import_hits(
    root: Path, repo_root: Path, pattern: re.Pattern[str]
) -> list[tuple[str, str]]:
    hits: list[tuple[str, str]] = []
    for path in iter_text_sources(root):
        if path.suffix.lower() not in (".java", ".kt", ".kts"):
            continue
        text = path.read_text(encoding="utf-8", errors="replace")
        rel = path.relative_to(repo_root).as_posix()
        for match in pattern.finditer(text):
            hits.append((rel, match.group(1)))
    return sorted(set(hits))


def check_presentation_source_tree(repo_root: Path, pico_requested: bool = False) -> list[str]:
    """Enforce one business/UI tree with per-variant presentation in sources."""
    problems: list[str] = []

    # TV and RayNeo sources must never mention PICO presentation.
    for flavor in ("tv", "rayneo"):
        base = repo_root / "src" / flavor
        if not base.is_dir():
            problems.append(f"source: missing src/{flavor} tree")
            continue
        for rel, token in find_token_hits(base, repo_root, PICO_SOURCE_TOKENS):
            problems.append(
                f"source: src/{flavor} must not reference PICO ({token}) in {rel}"
            )

    # The shared tree may call into PICO only through the Presentation facade.
    for rel, token in find_import_hits(repo_root / "src" / "tvcore", repo_root, PICO_IMPORT_RE):
        problems.append(
            f"source: src/tvcore must not import PICO directly ({token}) in {rel}; "
            "use the Presentation facade"
        )

    # PICO sources must never depend on RayNeo stereo presentation.
    pico = repo_root / "src" / "pico"
    if not pico.is_dir():
        if pico_requested:
            problems.append("source: --pico requested but src/pico tree is missing")
        return problems
    for rel, token in find_token_hits(pico, repo_root, RAYNEO_SOURCE_TOKENS):
        problems.append(f"source: src/pico must not reference RayNeo ({token}) in {rel}")

    return problems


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


def check_single_screen_layouts(
    aapt2: Path,
    apk: Path,
    layout_map: dict[str, list[str]],
    flavor: str = "tv",
    require_constraint_root: bool = False,
) -> list[str]:
    """TV and PICO both ship a plain single-screen, non-stereo layout tree."""
    problems: list[str] = []

    main_paths = sorted(set(layout_map.get("activity_main", [])))
    if not main_paths:
        problems.append(f"{flavor}: missing packaged layout/activity_main")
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
            problems.append(f"{flavor}: empty root element in {lp}")
            continue
        if any(token in root_tag.lower() for token in EYE_ROOT_TEXT):
            problems.append(f"{flavor}: stereo root element {root_tag} in {lp}")
        if require_constraint_root and not root_tag.endswith("ConstraintLayout"):
            problems.append(f"{flavor}: {lp} root is {root_tag}, expected ConstraintLayout")
        if root_attrs.get("width") != "-1" or root_attrs.get("height") != "-1":
            problems.append(f"{flavor}: {lp} root does not use match_parent ({root_attrs})")

    for name, expected_tags in TV_VIDEO_CONTAINERS.items():
        paths = sorted(set(layout_map.get(name, [])))
        if not paths:
            problems.append(f"{flavor}: missing packaged layout/{name}")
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
                    problems.append(f"{flavor}: {name} ({lp}) {tag} dims={nodes.get(tag)}")

    return problems


def parse_badging_metadata(
    badging: str,
    expected_pkg: str,
    required_min_sdk: int | None = None,
    accepted_label_prefix: str | None = None,
) -> tuple[dict[str, object] | None, list[str]]:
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
    elif required_min_sdk is not None and int(sdk_match.group(1)) != required_min_sdk:
        problems.append(f"expected minSdk {required_min_sdk}, got {int(sdk_match.group(1))}")
    label_match = re.search(r"^application-label:'([^']*)'", badging, re.M)
    if accepted_label_prefix is not None:
        if not label_match or not label_match.group(1).startswith(accepted_label_prefix):
            problems.append(
                f"unexpected application-label in badging: "
                f"{label_match.group(1) if label_match else None!r}"
            )
    elif not label_match or label_match.group(1) != "BBLL":
        problems.append(
            f"unexpected application-label in badging: "
            f"{label_match.group(1) if label_match else None!r}"
        )
    if problems:
        return None, problems
    return {
        "packageName": expected_pkg,
        "versionName": vn_match.group(1),
        "versionCode": int(vc_match.group(1)),
        "minSdk": int(sdk_match.group(1)),
    }, []


def meta_value_is_true(value_str: str | None, line: str) -> bool:
    """Interpret aapt2 xmltree boolean (=true / 0xffffffff) or integer (0x1 / 1) <meta-data> values."""
    if value_str is not None:
        return value_str.strip().lower() in ("true", "1", "yes")
    low = line.lower()
    if "0xffffffff" in low:
        return True
    # aapt2 prints boolean meta-data as `=true` and integer `1` as `=(type 0x10)0x1`.
    return bool(re.search(r"(?:=\(type 0x1[012]\)|=)(?:true|0x0*1|1)(?:\s|$)", low))


def check_update_manifest(manifest_tree: str, flavor: str, expected_pkg: str) -> list[str]:
    problems: list[str] = []
    expected_authority = f"{expected_pkg}.updates"
    found_variant = None
    found_mercury_app = None
    found_isspatial = None
    found_window_container_id = None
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
                found_mercury_app = meta_value_is_true(
                    vm_str.group(1) if vm_str else None, line
                )
            if cur_meta_name == PICO_MANIFEST_METADATA and (vm_str or vm_raw):
                found_isspatial = meta_value_is_true(
                    vm_str.group(1) if vm_str else None, line
                )
            if vm_str and cur_meta_name == PICO_WINDOW_CONTAINER_METADATA:
                found_window_container_id = vm_str.group(1)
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
    elif found_mercury_app is not None:
        problems.append(
            f"{flavor}: forbidden manifest meta-data com.rayneo.mercury.app present ({found_mercury_app!r})"
        )
    if flavor == "pico":
        if found_isspatial is not True:
            problems.append(
                f"pico: missing manifest meta-data {PICO_MANIFEST_METADATA}=true "
                f"(got {found_isspatial!r})"
            )
        if not found_window_container_id:
            problems.append(
                f"pico: missing manifest meta-data {PICO_WINDOW_CONTAINER_METADATA} "
                f"on launcher activity"
            )
    else:
        if found_isspatial is not None:
            problems.append(
                f"{flavor}: forbidden manifest meta-data {PICO_MANIFEST_METADATA} present "
                f"({found_isspatial!r})"
            )
        if found_window_container_id is not None:
            problems.append(
                f"{flavor}: forbidden manifest meta-data {PICO_WINDOW_CONTAINER_METADATA} present "
                f"({found_window_container_id!r})"
            )
    if found_provider_authority != expected_authority:
        problems.append(
            f"{flavor}: FileProvider authorities={found_provider_authority!r}, expected {expected_authority!r}"
        )
    return problems


def collect_eye_markers(classes: dict[str, list[str]], dex_blobs: list[bytes]) -> list[str]:
    class_hits = {
        desc
        for desc in classes
        if any(desc.startswith(p) for p in EYE_CLASS_PREFIXES)
        or any(tok in desc.lower() for tok in EYE_CLASS_TEXT)
    }
    string_hits = {
        marker for marker in EYE_STRING_MARKERS
        if any(marker.encode("utf-8") in blob for blob in dex_blobs)
    }
    return sorted(class_hits | string_hits)


def collect_pico_markers(classes: dict[str, list[str]], dex_blobs: list[bytes]) -> list[str]:
    class_hits = {desc for desc in classes if desc.startswith(PICO_MARKERS)}
    string_hits = {
        marker for marker in PICO_STRING_MARKERS
        if any(marker.encode("utf-8") in blob for blob in dex_blobs)
    }
    return sorted(class_hits | string_hits)


def check_variant_markers(
    flavor: str,
    classes: dict[str, list[str]],
    dex_blobs: list[bytes],
) -> tuple[list[str], list[str], list[str]]:
    """Cross-variant isolation gate.

    Returns ``(problems, eye_markers, pico_markers)``.  TV and RayNeo may never
    carry PICO presentation, PICO may never carry RayNeo stereo presentation,
    and each variant must keep the classes/strings its own channel needs.
    """
    problems: list[str] = []
    eye_hits = collect_eye_markers(classes, dex_blobs)
    pico_hits = collect_pico_markers(classes, dex_blobs)

    if flavor == "tv":
        if eye_hits:
            problems.append(f"tv: stereo markers leaked into TV APK: {eye_hits[:10]}")
        if pico_hits:
            problems.append(f"tv: PICO markers leaked into TV APK: {pico_hits[:10]}")
    elif flavor == "rayneo":
        for req in RAYNEO_REQUIRED_CLASSES:
            if req not in classes:
                problems.append(f"rayneo: missing stereo class {req}")
        if pico_hits:
            problems.append(f"rayneo: PICO markers leaked into RayNeo APK: {pico_hits[:10]}")
    elif flavor == "pico":
        if eye_hits:
            problems.append(f"pico: RayNeo/stereo markers leaked into PICO APK: {eye_hits[:10]}")
        for req in PICO_REQUIRED_CLASSES:
            if req not in classes:
                problems.append(f"pico: missing PICO runtime class {req}")
        if not any(desc.startswith(PICO_SPATIAL_PREFIX) for desc in classes):
            problems.append("pico: missing com.pico.spatial classes")
        if not pico_hits:
            problems.append("pico: no PICO markers found in DEX")
    else:
        raise ValueError(f"unknown variant: {flavor}")

    return problems, eye_hits, pico_hits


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

    digest = sha256_file(apk)
    size = apk.stat().st_size

    badging = run_text([str(aapt2), "dump", "badging", str(apk)])
    meta, meta_problems = parse_badging_metadata(
        badging,
        expected_pkg,
        required_min_sdk=VARIANT_MIN_SDK[flavor],
        accepted_label_prefix="BBLL" if flavor == "pico" else None,
    )
    problems.extend(f"{flavor}: {p}" for p in meta_problems)
    if meta is not None and metadata_out is not None:
        enriched = dict(meta)
        enriched.update(
            asset=VARIANT_ASSETS[flavor],
            sha256=digest,
            size=size,
        )
        metadata_out[flavor] = enriched

    dump_parts: list[str] = []
    dex_blobs: list[bytes] = []
    with tempfile.TemporaryDirectory() as tmp, zipfile.ZipFile(apk) as zf:
        dex_names = sorted(n for n in zf.namelist() if n.endswith(".dex"))
        if not dex_names:
            return [f"{flavor}: APK contains no DEX files"]
        for name in dex_names:
            raw = zf.read(name)
            dex_blobs.append(raw)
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

    marker_problems, all_eye_hits, pico_hits = check_variant_markers(flavor, classes, dex_blobs)
    problems.extend(marker_problems)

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

    if flavor in ("tv", "pico"):
        problems.extend(
            check_single_screen_layouts(
                aapt2,
                apk,
                layout_map,
                flavor,
                require_constraint_root=(flavor == "pico"),
            )
        )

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

    print(
        f"[{flavor}] {apk.name} ({size:,} B) sha256={digest} "
        f"dex_classes={len(classes)} manifest_comps={len(manifest_comps)} "
        f"xml_views={len(xml_views)} eye_markers={len(all_eye_hits)} "
        f"pico_markers={len(pico_hits)} problems={len(problems)}"
    )
    return problems


def resolve_apk(explicit: str | None, default_dir: Path) -> Path:
    if explicit:
        return Path(explicit)
    apks = sorted(default_dir.glob("*.apk"))
    if len(apks) != 1:
        raise SystemExit(f"Expected 1 APK in {default_dir}, found {len(apks)}: {[p.name for p in apks]}")
    return apks[0]


def check_version_consistency(
    variant_metadata: dict[str, dict[str, object]],
    flavors: tuple[str, ...] | list[str],
) -> list[str]:
    """Every built variant must publish the same human and numeric version."""
    present = [flavor for flavor in flavors if flavor in variant_metadata]
    if len(present) < 2:
        return []
    base_flavor = present[0]
    base = variant_metadata[base_flavor]
    problems: list[str] = []
    for flavor in present[1:]:
        meta = variant_metadata[flavor]
        for key in ("versionCode", "versionName"):
            if meta.get(key) != base.get(key):
                problems.append(
                    f"{flavor}: {key}={meta.get(key)!r} differs from "
                    f"{base_flavor} ({base.get(key)!r})"
                )
    return problems


def build_update_metadata(
    variant_metadata: dict[str, dict[str, object]],
    flavors: tuple[str, ...] | list[str] = VARIANT_ORDER,
) -> dict[str, object]:
    """Build the ``<!-- bbll-update ... -->`` payload for the built variants.

    Schema 1 stays unchanged for existing TV/RayNeo clients: every variant entry
    carries ``packageName``/``versionName``/``versionCode``/``minSdk`` and the
    top-level ``minSdk`` mirrors the TV build.  ``asset``/``sha256``/``size``
    are additive fields consumed by newer clients and release tooling.
    """
    variants: dict[str, dict[str, object]] = {}
    for flavor in flavors:
        meta = variant_metadata.get(flavor)
        if meta is None:
            continue
        variants[flavor] = {
            "asset": meta.get("asset", VARIANT_ASSETS[flavor]),
            "packageName": meta["packageName"],
            "versionName": meta["versionName"],
            "versionCode": meta["versionCode"],
            "sha256": meta["sha256"],
            "size": meta["size"],
            "minSdk": meta["minSdk"],
        }
    payload: dict[str, object] = {"schema": 1}
    tv_meta = variant_metadata.get("tv")
    if tv_meta is not None:
        payload["minSdk"] = tv_meta["minSdk"]
    payload["variants"] = variants
    return payload


def build_parser() -> argparse.ArgumentParser:
    parser = argparse.ArgumentParser(
        description="Verify TV, RayNeo and PICO release APKs."
    )
    parser.add_argument("--repo", default=".", help="Repository root directory")
    parser.add_argument(
        "--tv-apk", "--tv", dest="tv_apk", help="Path to TV release APK"
    )
    parser.add_argument(
        "--rayneo-apk", "--rayneo", dest="rayneo_apk", help="Path to RayNeo release APK"
    )
    parser.add_argument(
        "--pico-apk",
        "--pico",
        dest="pico_apk",
        help=(
            "Path to PICO release APK (optional for legacy TV/RayNeo-only callers; "
            "CI and Release always pass it)"
        ),
    )
    parser.add_argument("--build-tools", help="Android SDK build-tools directory containing aapt2 and dexdump")
    parser.add_argument(
        "--check-source-tree",
        action="store_true",
        help="Fail on tracked binary artifacts or cross-variant source leaks",
    )
    parser.add_argument("--write-checksums", help="Write SHA256SUMS file for verified APKs")
    parser.add_argument("--write-update-metadata", help="Write <!-- bbll-update ... --> release metadata comment")
    return parser


def main() -> int:
    args = build_parser().parse_args()

    repo_root = Path(args.repo).resolve()
    bt = find_build_tools(args.build_tools)
    aapt2 = bt / exe_name("aapt2")
    dexdump = bt / exe_name("dexdump")

    tv_apk = resolve_apk(args.tv_apk, repo_root / "app/build/outputs/apk/tv/release")
    rayneo_apk = resolve_apk(args.rayneo_apk, repo_root / "app/build/outputs/apk/rayneo/release")
    pico_apk = (
        resolve_apk(args.pico_apk, repo_root / "app/build/outputs/apk/pico/release")
        if args.pico_apk
        else None
    )

    problems: list[str] = []
    variant_metadata: dict[str, dict[str, object]] = {}
    if args.check_source_tree:
        problems.extend(check_source_tree(repo_root))
        problems.extend(check_presentation_source_tree(repo_root, pico_requested=pico_apk is not None))
    problems.extend(
        audit_apk("tv", VARIANT_PACKAGES["tv"], tv_apk, aapt2, dexdump, variant_metadata)
    )
    problems.extend(
        audit_apk("rayneo", VARIANT_PACKAGES["rayneo"], rayneo_apk, aapt2, dexdump, variant_metadata)
    )
    if pico_apk is not None:
        problems.extend(
            audit_apk("pico", VARIANT_PACKAGES["pico"], pico_apk, aapt2, dexdump, variant_metadata)
        )

    built_flavors = ["tv", "rayneo"] + (["pico"] if pico_apk is not None else [])
    problems.extend(check_version_consistency(variant_metadata, built_flavors))

    if problems:
        for item in problems:
            print(f"FAIL: {item}", file=sys.stderr)
        return 1

    if args.write_checksums:
        out = Path(args.write_checksums)
        out.parent.mkdir(parents=True, exist_ok=True)
        apks = [tv_apk, rayneo_apk] + ([pico_apk] if pico_apk is not None else [])
        lines = [f"{sha256_file(apk)}  {apk.name}" for apk in apks]
        out.write_text("\n".join(lines) + "\n", encoding="utf-8")

    if args.write_update_metadata:
        payload = build_update_metadata(variant_metadata, built_flavors)
        comment = f"<!-- bbll-update {json.dumps(payload, separators=(',', ':'))} -->"
        out = Path(args.write_update_metadata)
        out.parent.mkdir(parents=True, exist_ok=True)
        out.write_text(comment + "\n", encoding="utf-8")

    print("ALL RELEASE APK CHECKS PASSED")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
