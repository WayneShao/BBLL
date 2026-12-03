#!/usr/bin/env python3
"""Build the TV resource baseline (``src/tvcore``) with AAPT2.

This tool is the only supported way to turn the canonical source tree into a
compiled resource package.  It reads exactly three inputs:

    src/tvcore/AndroidManifest.xml
    src/tvcore/res/
    src/tvcore/assets/

and never opens an APK, an ``resources.arsc``, a smali tree, or apktool output.

Usage
-----
    python tools/compile_tv_resources.py                # compile + link
    python tools/compile_tv_resources.py --check-format # validate 9-patches only
    python tools/compile_tv_resources.py --check-assets # validate assets only
    python tools/compile_tv_resources.py --repair-ninepatch
    python tools/compile_tv_resources.py --repair-ninepatch --apply

Asset gate
----------
``assets/dexopt/baseline.prof`` and ``baseline.profm`` are binary profiles of the
``classes.dex`` they were captured from, and a ``.dex`` under ``assets/`` is code
by another name.  Both are stale as soon as this tree rebuilds its classes, so
``--assets`` is validated before anything is compiled or linked and such files
are refused.  A fresh profile must come from a real app build; it is never
copied out of the reference APK.  The gate runs before the link step (in fact
before the toolchain is even located), so a rejected input writes no output.

Generated bindings
------------------
A successful link also writes the machine-generated bindings next to the
package, so downstream Java builds never need the hand-decompiled ``R.java``:

    <out-dir>/generated/com/xx/blbl/R.java   (aapt2 link --java)
    <out-dir>/R.txt                          (aapt2 link --output-text-symbols)

Both are deleted before compile and re-created by the link, and the build only
reports success when all three of ``linked.apk``, ``R.java`` and ``R.txt`` exist
and are non-empty.  Every failed build-mode run clears them: the asset gate, a
failed compile, a failed link, and a link that reports success without writing
one of the three products.  No older or truncated ``R.java``/``R.txt``/
``linked.apk`` is left behind that a caller might mistake for a fresh one.  The
check-only modes (``--check-assets``, ``--check-format``, ``--repair-ninepatch``)
never touch an existing output directory.

The ``generated`` directory belongs to the caller and may hold unrelated files,
so cleanup removes only the files aapt2 writes for this manifest's package
(``<package>/R.java`` and ``<package>/Manifest.java``) and then prunes those
package directories only while they are empty.

``--repair-ninepatch`` exists because a decoded APK stores nine-patches in
AAPT's *compiled* form (content bitmap plus an ``npTc`` chunk, no marker
border).  AAPT2 ignores ``npTc`` and would silently ship every nine-patch
without its 1px border, losing the stretch geometry.  The repair step rebuilds
a proper *source* nine-patch (1px transparent marker border) from ``npTc``,
preserving pixels, stretch divs and padding.  It is a one-time import helper
and is a no-op on a tree that already holds source-form nine-patches.

Environment
-----------
``--aapt2`` / ``--android-jar`` override discovery; otherwise ``AAPT2`` and
``ANDROID_JAR`` are honoured, then ``ANDROID_SDK_ROOT`` / ``ANDROID_HOME``
(``build-tools/*/aapt2``, ``platforms/android-*/android.jar``), then ``PATH``.
"""

from __future__ import annotations

import argparse
import os
import re
import shutil
import struct
import subprocess
import sys
import tempfile
import zlib

PNG_SIG = b"\x89PNG\r\n\x1a\n"
ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
DEFAULT_RES = os.path.join(ROOT, "src", "tvcore", "res")
DEFAULT_MANIFEST = os.path.join(ROOT, "src", "tvcore", "AndroidManifest.xml")
DEFAULT_ASSETS = os.path.join(ROOT, "src", "tvcore", "assets")
DEFAULT_OUT = os.path.join(ROOT, "out", "tv-res-build")

#: Asset payloads that are only valid for the exact DEX build they came from.
#: ``baseline.prof``/``baseline.profm`` encode the method and class layout of one
#: particular ``classes.dex``; a ``.dex`` file under ``assets/`` is executable
#: code.  This tool links resources only, so neither may enter the build.
FORBIDDEN_ASSET_SUFFIXES = (".prof", ".profm", ".dex")
FORBIDDEN_ASSET_DIRS = ("dexopt",)


def iter_asset_files(assets_dir):
    """Yield ``(absolute_path, posix_relative_path)`` for every asset file."""
    if not os.path.isdir(assets_dir):
        return
    for base, dirs, files in os.walk(assets_dir):
        dirs.sort()
        for name in sorted(files):
            path = os.path.join(base, name)
            yield path, os.path.relpath(path, assets_dir).replace(os.sep, "/")


def forbidden_assets(assets_dir):
    """Return ``[(relpath, reason)]`` for assets that must never be packaged."""
    found = []
    for _, rel in iter_asset_files(assets_dir):
        if rel.lower().endswith(FORBIDDEN_ASSET_SUFFIXES):
            found.append((rel, "DEX-bound artifact from the old APK"))
        elif any(part.lower() in FORBIDDEN_ASSET_DIRS for part in rel.split("/")[:-1]):
            found.append((rel, "old-APK profile directory"))
    return found


def check_assets(assets_dir):
    """Refuse APK-derived code/profile payload before compile or link.

    A profile is a snapshot of concrete class/method layouts, so copying one from
    the reference APK into the canonical tree would ship an optimisation hint for
    code this tree does not produce.  Returning non-zero here means nothing was
    written to disk.
    """
    offenders = forbidden_assets(assets_dir)
    if not offenders:
        return 0
    print("refusing to package assets bound to the old APK's DEX:", file=sys.stderr)
    for rel, reason in offenders:
        print("  %-46s %s" % (rel, reason), file=sys.stderr)
    print("", file=sys.stderr)
    print("baseline.prof/.profm describe the classes.dex they were captured from, "
          "and an assets/ .dex is code.\nCopied into src/tvcore they stay stale: "
          "the profile would point at methods this tree does\nnot build.  Generate "
          "a fresh profile from a real app build instead, or drop the file.\n"
          "Nothing was compiled or linked.", file=sys.stderr)
    return 2


# --------------------------------------------------------------------------- #
# toolchain discovery
# --------------------------------------------------------------------------- #
def _version_key(name):
    return [int(x) for x in name.replace("android-", "").replace("-", ".").split(".")
            if x.isdigit()]


def _pick(base, wanted, suffix):
    """Choose ``<base>/<version>/<suffix>``, preferring ``wanted``."""
    if not os.path.isdir(base):
        return None, None
    versions = [d for d in os.listdir(base)
                if os.path.isfile(os.path.join(base, d, suffix))]
    if not versions:
        return None, None
    if wanted in versions:
        return os.path.join(base, wanted, suffix), wanted
    best = max(versions, key=_version_key)
    return os.path.join(base, best, suffix), best


#: The toolchain the baseline was verified against.  Other versions may add or
#: drop qualifiers and are therefore only used as a fallback.
VALIDATED_BUILD_TOOLS = "35.0.0"
VALIDATED_PLATFORM = "android-35"


def find_toolchain(aapt2=None, android_jar=None):
    sdk_roots = [os.environ.get(v) for v in ("ANDROID_SDK_ROOT", "ANDROID_HOME")]
    sdk_roots = [p for p in sdk_roots if p and os.path.isdir(p)]
    notes = []

    if not aapt2:
        aapt2 = os.environ.get("AAPT2")
    if not aapt2:
        for root in sdk_roots:
            found, version = _pick(os.path.join(root, "build-tools"),
                                   VALIDATED_BUILD_TOOLS,
                                   "aapt2.exe" if os.name == "nt" else "aapt2")
            if found:
                aapt2 = found
                if version != VALIDATED_BUILD_TOOLS:
                    notes.append("build-tools %s used; baseline was verified with %s"
                                 % (version, VALIDATED_BUILD_TOOLS))
                break
    if not aapt2:
        aapt2 = shutil.which("aapt2")
    if not aapt2 or not os.path.isfile(aapt2):
        raise SystemExit("aapt2 not found; pass --aapt2 or set AAPT2")

    if not android_jar:
        android_jar = os.environ.get("ANDROID_JAR")
    if not android_jar:
        for root in sdk_roots:
            found, version = _pick(os.path.join(root, "platforms"),
                                   VALIDATED_PLATFORM, "android.jar")
            if found:
                android_jar = found
                if version != VALIDATED_PLATFORM:
                    notes.append("platform %s used; baseline was verified with %s"
                                 % (version, VALIDATED_PLATFORM))
                break
    if not android_jar or not os.path.isfile(android_jar):
        raise SystemExit("android.jar not found; pass --android-jar or set ANDROID_JAR")

    for note in notes:
        print("warning: " + note, file=sys.stderr)
    return os.path.abspath(aapt2), os.path.abspath(android_jar)


# --------------------------------------------------------------------------- #
# PNG / nine-patch helpers
# --------------------------------------------------------------------------- #
def read_chunks(data):
    if data[:8] != PNG_SIG:
        raise ValueError("not a PNG")
    chunks, i = {}, 8
    while i + 8 <= len(data):
        length = struct.unpack(">I", data[i:i + 4])[0]
        name = data[i + 4:i + 8].decode("latin1")
        chunks.setdefault(name, data[i + 8:i + 8 + length])
        i += 12 + length
        if name == "IEND":
            break
    return chunks


def _paeth(a, b, c):
    p = a + b - c
    pa, pb, pc = abs(p - a), abs(p - b), abs(p - c)
    if pa <= pb and pa <= pc:
        return a
    return b if pb <= pc else c


def decode_rgba(chunks):
    w, h, depth, ctype, _, _, interlace = struct.unpack(">IIBBBBB", chunks["IHDR"])
    if depth != 8 or interlace != 0:
        raise ValueError("unsupported PNG (bit depth %d, interlace %d)" % (depth, interlace))
    nch = {0: 1, 2: 3, 4: 2, 6: 4}.get(ctype)
    if nch is None:
        raise ValueError("unsupported PNG colour type %d" % ctype)
    raw = zlib.decompress(chunks["IDAT"])
    stride, prev, rows, pos = w * nch, bytearray(w * nch), [], 0
    for _ in range(h):
        filt = raw[pos]
        pos += 1
        line = bytearray(raw[pos:pos + stride])
        pos += stride
        if filt == 1:
            for x in range(nch, stride):
                line[x] = (line[x] + line[x - nch]) & 0xFF
        elif filt == 2:
            for x in range(stride):
                line[x] = (line[x] + prev[x]) & 0xFF
        elif filt == 3:
            for x in range(stride):
                a = line[x - nch] if x >= nch else 0
                line[x] = (line[x] + ((a + prev[x]) >> 1)) & 0xFF
        elif filt == 4:
            for x in range(stride):
                a = line[x - nch] if x >= nch else 0
                c = prev[x - nch] if x >= nch else 0
                line[x] = (line[x] + _paeth(a, prev[x], c)) & 0xFF
        elif filt != 0:
            raise ValueError("bad PNG filter %d" % filt)
        rows.append(bytes(line))
        prev = line
    pixels = []
    for row in rows:
        out = []
        for x in range(w):
            v = row[x * nch:(x + 1) * nch]
            if ctype == 6:
                out.append(tuple(v))
            elif ctype == 4:
                out.append((v[0], v[0], v[0], v[1]))
            elif ctype == 2:
                out.append((v[0], v[1], v[2], 255))
            else:
                out.append((v[0], v[0], v[0], 255))
        pixels.append(out)
    return w, h, pixels


def encode_rgba(path, pixels):
    h, w = len(pixels), len(pixels[0])
    raw = b"".join(b"\x00" + b"".join(bytes(p) for p in row) for row in pixels)

    def chunk(name, body):
        return (struct.pack(">I", len(body)) + name + body
                + struct.pack(">I", zlib.crc32(name + body) & 0xFFFFFFFF))

    data = (PNG_SIG
            + chunk(b"IHDR", struct.pack(">IIBBBBB", w, h, 8, 6, 0, 0, 0))
            + chunk(b"IDAT", zlib.compress(raw, 9))
            + chunk(b"IEND", b""))
    with open(path, "wb") as fh:
        fh.write(data)


def parse_np9(chunks):
    """Decode the ``npTc`` chunk of a compiled nine-patch."""
    v = chunks["npTc"]
    nx, ny, ncol = v[1], v[2], v[3]
    xoff = struct.unpack("<i", v[4:8])[0]
    yoff = struct.unpack("<i", v[8:12])[0]
    coff = struct.unpack("<i", v[28:32])[0]
    pl, pr, pt, pb = (struct.unpack(">i", v[12 + 4 * k:16 + 4 * k])[0] for k in range(4))

    def ints(base, count):
        return [struct.unpack(">i", v[base + 4 * k:base + 4 * k + 4])[0] for k in range(count)]

    return {"xs": ints(xoff, nx), "ys": ints(yoff, ny),
            "pl": pl, "pr": pr, "pt": pt, "pb": pb,
            "colors": [v[coff + 4 * k:coff + 4 * k + 4].hex() for k in range(ncol)]}


def ninepatch_to_source(out_path, w, h, pixels, nine):
    """Wrap compiled content in the 1px marker border aapt2 expects."""
    W, H = w + 2, h + 2
    out = [[(0, 0, 0, 0)] * W for _ in range(H)]
    for y in range(h):
        row, dst = pixels[y], out[y + 1]
        for x in range(w):
            dst[x + 1] = row[x]
    marker = (0, 0, 0, 255)
    for k in range(0, len(nine["xs"]), 2):
        start, end = nine["xs"][k], nine["xs"][k + 1]
        for x in range(start + 1, end + 1):
            if 1 <= x <= W - 2:
                out[0][x] = marker
    for k in range(0, len(nine["ys"]), 2):
        start, end = nine["ys"][k], nine["ys"][k + 1]
        for y in range(start + 1, end + 1):
            if 1 <= y <= H - 2:
                out[y][0] = marker
    # Bottom/right rows encode the content padding box.  They must always be
    # present: aapt derives a non-zero default padding when they are missing,
    # whereas padding 0 is expressed by a run spanning the whole content edge.
    left, right = 1 + nine["pl"], w - nine["pr"]
    for x in range(left, right + 1):
        if 1 <= x <= W - 2:
            out[H - 1][x] = marker
    top, bottom = 1 + nine["pt"], h - nine["pb"]
    for y in range(top, bottom + 1):
        if 1 <= y <= H - 2:
            out[y][W - 1] = marker
    encode_rgba(out_path, out)
    return W, H


def ninepatches(res_dir):
    found = []
    for base, _, files in os.walk(res_dir):
        for name in files:
            if name.endswith(".9.png"):
                found.append(os.path.join(base, name))
    return sorted(found)


def iter_ninepatches(res_dir):
    for path in ninepatches(res_dir):
        with open(path, "rb") as fh:
            chunks = read_chunks(fh.read())
        yield path, chunks


# --------------------------------------------------------------------------- #
# commands
# --------------------------------------------------------------------------- #
def cmd_check_format(res_dir):
    problems, compiled, source = [], 0, 0
    for path, chunks in iter_ninepatches(res_dir):
        rel = os.path.relpath(path, res_dir).replace("\\", "/")
        if "npTc" in chunks:
            compiled += 1
            problems.append(NULLABLE_REPAIR % rel)
            continue
        if "npOl" in chunks:
            problems.append("%s: still carries a compiled npOl chunk" % rel)
            continue
        try:
            w, h, _ = decode_rgba(chunks)
        except ValueError as exc:
            problems.append("%s: %s" % (rel, exc))
            continue
        source += 1
    total = compiled + source
    print("nine-patches: %d total, %d source form, %d compiled form" % (total, source, compiled))
    for msg in problems:
        print("  " + msg)
    return 0 if source == total or total == 0 else 1


NULLABLE_REPAIR = "%s: compiled form (npTc) -- run --repair-ninepatch"


def cmd_repair_ninepatch(res_dir, apply_changes):
    changed = skipped = failed = 0
    for path, chunks in iter_ninepatches(res_dir):
        rel = os.path.relpath(path, res_dir).replace("\\", "/")
        if "npTc" not in chunks:
            skipped += 1
            continue
        try:
            nine = parse_np9(chunks)
            w, h, pixels = decode_rgba(chunks)
        except (ValueError, KeyError, struct.error) as exc:
            failed += 1
            print("FAIL %s: %s" % (rel, exc))
            continue
        changed += 1
        fd, tmp = tempfile.mkstemp(suffix=".png")
        os.close(fd)
        try:
            W, H = ninepatch_to_source(tmp, w, h, pixels, nine)
            if apply_changes:
                os.replace(tmp, path)
            print("ok   %-58s %dx%d -> %dx%d" % (rel, w, h, W, H))
        finally:
            if os.path.exists(tmp):
                os.remove(tmp)
    print("repaired=%d already-source=%d failed=%d apply=%s"
          % (changed, skipped, failed, apply_changes))
    if changed and not apply_changes:
        print("dry run: re-run with --apply to rewrite the files")
    return 1 if failed else 0


MANIFEST_PACKAGE = re.compile(r'<manifest\b[^>]*?\bpackage\s*=\s*"([^"]+)"')


def manifest_package(manifest_path):
    """Return the Java package declared by ``<manifest package="...">``."""
    try:
        with open(manifest_path, encoding="utf-8", errors="replace") as fh:
            match = MANIFEST_PACKAGE.search(fh.read())
    except OSError:
        return None
    return match.group(1).strip() if match else None


def _remove_products(compiled, apk, r_txt, java_dir, package):
    """Drop every product this build owns, including partial aapt2 output.

    ``java_dir`` is caller-supplied and may contain unrelated files, so only the
    ``R.java``/``Manifest.java`` that aapt2 writes for ``package`` are removed;
    the package directories are pruned only while they are empty.
    """
    for path in (compiled, apk, r_txt):
        if os.path.exists(path):
            os.remove(path)
    if not package:
        return
    owned_dir = os.path.join(java_dir, *package.split("."))
    for name in ("R.java", "Manifest.java"):
        path = os.path.join(owned_dir, name)
        if os.path.isfile(path):
            os.remove(path)
    while (os.path.isdir(owned_dir)
           and os.path.abspath(owned_dir) != os.path.abspath(java_dir)):
        try:
            os.rmdir(owned_dir)
        except OSError:
            break          # still holds caller files (or was never created)
        owned_dir = os.path.dirname(owned_dir)


def _build_products(out_dir):
    out_dir = os.path.abspath(out_dir)
    return (os.path.join(out_dir, "compiled.zip"),
            os.path.join(out_dir, "linked.apk"),
            os.path.join(out_dir, "R.txt"),
            os.path.join(out_dir, "generated"))


def _clear_stale_products(args):
    """Clear products of an earlier build without creating the output dir."""
    compiled, apk, r_txt, java_dir = _build_products(args.out_dir)
    _remove_products(compiled, apk, r_txt, java_dir,
                     manifest_package(args.manifest))


def cmd_build(args, aapt2, android_jar):
    out_dir = os.path.abspath(args.out_dir)
    compiled, apk, r_txt, java_dir = _build_products(out_dir)
    package = manifest_package(args.manifest)

    # A rejected tree is a failed build, not a no-op: the previous run's APK and
    # bindings must not survive it looking current.
    rejected = check_assets(os.path.abspath(args.assets))
    if rejected:
        _remove_products(compiled, apk, r_txt, java_dir, package)
        return rejected

    os.makedirs(out_dir, exist_ok=True)
    # Remove every previous product before doing any work.  If compile or link
    # fails later, no old R.java / R.txt / APK is left to look like a success.
    _remove_products(compiled, apk, r_txt, java_dir, package)

    compile_cmd = [aapt2, "compile", "--dir", args.res, "-o", compiled]
    print("$ " + " ".join(compile_cmd))
    res = subprocess.run(compile_cmd, capture_output=True, text=True,
                         encoding="utf-8", errors="replace")
    if res.stdout.strip():
        print(res.stdout.rstrip())
    if res.returncode != 0:
        _remove_products(compiled, apk, r_txt, java_dir, package)
        print(res.stderr.rstrip(), file=sys.stderr)
        print("aapt2 compile failed with exit code %d" % res.returncode, file=sys.stderr)
        return res.returncode
    print("compile ok: %s (%d bytes)" % (compiled, os.path.getsize(compiled)))

    link_cmd = [aapt2, "link", "-o", apk, "-I", android_jar,
                "--manifest", args.manifest,
                "--java", java_dir,
                "--output-text-symbols", r_txt]
    # An empty assets directory is omitted: aapt2 would otherwise record an empty
    # assets/ entry, and the reference package has none.
    if next(iter_asset_files(args.assets), None) is not None:
        link_cmd += ["-A", args.assets]
    # Without this flag aapt2 duplicates every vector drawable that uses
    # android:fillType into a -v22 configuration, which the reference package
    # does not contain.
    link_cmd.append("--no-version-vectors")
    link_cmd.append(compiled)
    print("$ " + " ".join(link_cmd))
    res = subprocess.run(link_cmd, capture_output=True, text=True,
                         encoding="utf-8", errors="replace")
    if res.stdout.strip():
        print(res.stdout.rstrip())
    if res.returncode != 0:
        _remove_products(compiled, apk, r_txt, java_dir, package)
        print(res.stderr.rstrip(), file=sys.stderr)
        print("aapt2 link failed with exit code %d" % res.returncode, file=sys.stderr)
        return res.returncode
    print("link ok: %s (%d bytes)" % (apk, os.path.getsize(apk)))

    r_java = next((os.path.join(base, name)
                   for base, _, files in os.walk(java_dir)
                   for name in sorted(files) if name == "R.java"), None)
    missing = []
    if not r_java or not os.path.getsize(r_java):
        missing.append("generated R.java")
    if not os.path.isfile(r_txt) or not os.path.getsize(r_txt):
        missing.append("R.txt")
    if not os.path.isfile(apk) or not os.path.getsize(apk):
        missing.append("linked.apk")
    if missing:
        _remove_products(compiled, apk, r_txt, java_dir, package)
        print("link reported success but did not produce: %s"
              % ", ".join(missing), file=sys.stderr)
        return 1
    print("bindings ok: %s (%d bytes)" % (r_java, os.path.getsize(r_java)))
    print("symbols  ok: %s (%d bytes)" % (r_txt, os.path.getsize(r_txt)))

    if res.stderr.strip():
        print(res.stderr.rstrip(), file=sys.stderr)
    return 0


def main(argv=None):
    ap = argparse.ArgumentParser(description="Compile the BBLL TV resource baseline with AAPT2.")
    ap.add_argument("--res", default=DEFAULT_RES, help="resource directory")
    ap.add_argument("--manifest", default=DEFAULT_MANIFEST, help="AndroidManifest.xml")
    ap.add_argument("--assets", default=DEFAULT_ASSETS, help="assets directory")
    ap.add_argument("--out-dir", default=DEFAULT_OUT, help="output directory")
    ap.add_argument("--aapt2", help="path to aapt2")
    ap.add_argument("--android-jar", help="path to android.jar")
    ap.add_argument("--check-format", action="store_true",
                    help="only validate that nine-patches are in source form")
    ap.add_argument("--check-assets", action="store_true",
                    help="only validate that --assets holds no APK-derived DEX/profile payload")
    ap.add_argument("--repair-ninepatch", action="store_true",
                    help="convert compiled-form nine-patches to source form")
    ap.add_argument("--apply", action="store_true",
                    help="with --repair-ninepatch, rewrite files (default: dry run)")
    args = ap.parse_args(argv)

    if args.check_assets:
        return check_assets(os.path.abspath(args.assets))

    for label, path in (("resource dir", args.res), ("manifest", args.manifest)):
        if not os.path.exists(path):
            raise SystemExit("%s not found: %s" % (label, path))

    if args.check_format:
        return cmd_check_format(args.res)
    if args.repair_ninepatch:
        return cmd_repair_ninepatch(args.res, args.apply)

    # Gate the input before toolchain discovery so a rejected tree fails fast and
    # can never reach compile, let alone link.  Build mode is a real run, so an
    # earlier run's products are cleared as part of this failure; the check-only
    # modes above return before this point and never touch the output directory.
    rejected = check_assets(os.path.abspath(args.assets))
    if rejected:
        _clear_stale_products(args)
        return rejected

    aapt2, android_jar = find_toolchain(args.aapt2, args.android_jar)
    print("aapt2      : %s" % aapt2)
    print("android.jar: %s" % android_jar)
    return cmd_build(args, aapt2, android_jar)


if __name__ == "__main__":
    sys.exit(main())
