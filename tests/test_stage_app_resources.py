"""The AGP view of the canonical resource tree must be derived, not edited.

``src/tvcore/res`` cannot be handed to AGP unchanged: ``values/public.xml`` pins
the original APK's resource ids and ``values/attrs.xml`` re-declares attributes
whose AARs define them too, which AAPT2 rejects as duplicate strong definitions.
``tools/stage_app_resources.py`` produces the derived tree.

These tests pin the derivation rules without needing Gradle:

* only top-level ``<attr>`` declarations owned *strongly* by a library are
  dropped; a library that merely references an attribute does not own it, and
  the app's own ``declare-styleable`` members are never touched;
* an app ``<style>`` is dropped only when every applicable library declaration
  covers it (same parent, no extra or changed item); an app override is kept;
* an app resource file is dropped only when the library's same path is
  semantically identical (XML modulo comments/whitespace/attribute order/
  ``tools:``/``@+id`` spelling) and declares no extra id; binaries must be
  byte-identical;
* every other file is copied byte-for-byte, and only ``public.xml`` is omitted;
* library ownership comes from explicit directories or Gradle's ``file-map.txt``,
  and app/generated/merged dirs listed there are not mistaken for libraries;
* the destination is owned, so ``--check`` detects drift and a mistyped
  directory cannot be deleted without ``--force``.
"""

import json
import os
import shutil
import subprocess
import sys
import tempfile
import unittest
import xml.etree.ElementTree as ET
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
TOOL = ROOT / "tools" / "stage_app_resources.py"
FILE_MAP = (ROOT / "app" / "build" / "intermediates" / "source_set_path_map"
            / "tvDebug" / "mapTvDebugSourceSetPaths" / "file-map.txt")

ATTRS = """<?xml version="1.0" encoding="utf-8"?>
<resources>
    <!-- app-specific overlay attrs, kept verbatim -->
    <attr name="yt_icon" format="reference">
    </attr>
    <attr name="libOwned" format="reference|color">
        <enum name="one" value="1"/>
    </attr>
    <attr name="libReferencedOnly" format="boolean">
    </attr>
    <declare-styleable name="YouTubeOverlay">
        <attr name="yt_icon"/>
        <attr name="libOwned"/>
    </declare-styleable>
</resources>
"""

LIB_ATTRS = """<?xml version="1.0" encoding="utf-8"?>
<resources>
    <attr name="libOwned" format="color|reference">
        <enum name="one" value="1"/>
        <enum name="two" value="2"/>
    </attr>
    <declare-styleable name="LibStyleable">
        <attr name="libReferencedOnly"/>
    </declare-styleable>
</resources>
"""


def run_tool(*args):
    return subprocess.run([sys.executable, str(TOOL), *map(str, args)],
                          capture_output=True, text=True)


def write(path, text):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_bytes(text.encode("utf-8") if isinstance(text, str) else text)


def local(tag):
    return tag.rsplit("}", 1)[-1]


def top_level_attrs(path):
    root = ET.parse(path).getroot()
    return [element.get("name") for element in root
            if local(element.tag) == "attr"]


def styleable_members(path, name):
    root = ET.parse(path).getroot()
    for element in root:
        if local(element.tag) == "declare-styleable" and element.get("name") == name:
            return [child.get("name") for child in element
                    if local(child.tag) == "attr"]
    return []


def hashes(root):
    result = {}
    for path in sorted(root.rglob("*")):
        if path.is_file():
            result[path.relative_to(root).as_posix()] = path.read_bytes()
    return result


class StagingRules(unittest.TestCase):
    def setUp(self):
        (ROOT / "out").mkdir(exist_ok=True)
        self._tmp = tempfile.TemporaryDirectory(dir=str(ROOT / "out"))
        self.tmp = Path(self._tmp.name)
        self.src = self.tmp / "src"
        self.lib = self.tmp / "lib"
        write(self.src / "values" / "attrs.xml", ATTRS)
        write(self.lib / "values" / "attrs.xml", LIB_ATTRS)

    def tearDown(self):
        self._tmp.cleanup()

    def stage(self, *extra):
        out = self.tmp / "staged"
        proc = run_tool("--src", self.src, "--out-dir", out,
                        "--library-res", self.lib, *extra)
        return proc, out

    def test_drops_only_strongly_owned_top_level_attrs(self):
        proc, out = self.stage()
        self.assertEqual(proc.returncode, 0, proc.stderr)

        remaining = top_level_attrs(out / "values" / "attrs.xml")
        self.assertEqual(sorted(remaining), ["libReferencedOnly", "yt_icon"])

        # The app's own styleable keeps its members, including the library-owned
        # name: that is a nested reference, not a redefinition.
        self.assertEqual(styleable_members(out / "values" / "attrs.xml",
                                           "YouTubeOverlay"),
                         ["yt_icon", "libOwned"])
        text = (out / "values" / "attrs.xml").read_text(encoding="utf-8")
        self.assertIn("app-specific overlay attrs, kept verbatim", text)
        self.assertIn("dropped 1 app attr declarations", proc.stdout)
        self.assertIn("kept 2 app-defined attrs", proc.stdout)

    def test_reports_divergent_library_declarations(self):
        report = self.tmp / "report.json"
        proc, _out = self.stage("--report", report)
        self.assertEqual(proc.returncode, 0, proc.stderr)
        data = json.loads(report.read_text(encoding="utf-8"))
        # The dump declares one enum where the AAR declares two; the AAR wins,
        # but the difference must be recorded rather than silently dropped.
        self.assertEqual(data["divergent_attrs"], ["libOwned"])
        self.assertEqual(data["dropped_attr_count"], 1)
        self.assertEqual(data["dropped_attrs"], ["libOwned"])
        self.assertEqual(sorted(data["kept_attrs"]),
                         ["libReferencedOnly", "yt_icon"])

    def test_copies_every_other_file_byte_for_byte(self):
        payloads = {
            "values/public.xml": "<resources><public type=\"string\" "
                                 "name=\"app_name\" id=\"0x7f010001\"/></resources>",
            "values/strings.xml": "<resources><string name=\"app_name\">BBLL"
                                  "</string></resources>",
            "values-zh-rCN/strings.xml": "<resources><string name=\"app_name\">"
                                         "哔哩哔哩</string></resources>",
            "values-hdpi/dimens.xml": "<resources><dimen name=\"x\">1dp"
                                      "</dimen></resources>",
            "layout/main.xml": "<FrameLayout/>",
            "layout-sw600dp/main.xml": "<FrameLayout/>",
            "drawable-hdpi/logo.png": b"\x89PNG\r\n\x1a\n\x00logo",
            "mipmap-anydpi-v26/ic_launcher.xml": "<adaptive-icon/>",
            "raw/seed.bin": b"\x00\x01\x02",
            "font/app.ttf": b"ttf",
        }
        for relative, payload in payloads.items():
            write(self.src / relative, payload)

        proc, out = self.stage()
        self.assertEqual(proc.returncode, 0, proc.stderr)

        self.assertFalse((out / "values" / "public.xml").exists())
        before = hashes(self.src)
        after = hashes(out)
        before.pop("values/public.xml")
        before.pop("values/attrs.xml")
        after.pop("values/attrs.xml")
        self.assertEqual(after, before)

    def test_file_map_ignores_app_generated_and_merged_dirs(self):
        source = self.tmp / "app" / "src" / "res"
        write(source / "values" / "attrs.xml",
              '<resources><attr name="shared" format="reference"/>'
              '<attr name="mergedOnly" format="reference"/>'
              '<attr name="srcOnly" format="reference"/></resources>')
        aar = self.tmp / "cache" / "transformed" / "material-1.12.0" / "res"
        write(aar / "values" / "attrs.xml",
              '<resources><attr name="shared" format="reference"/></resources>')
        merged = (self.tmp / "app" / "build" / "intermediates"
                  / "incremental" / "tvDebug" / "merged.dir")
        write(merged / "values" / "attrs.xml",
              '<resources><attr name="mergedOnly" format="reference"/>'
              '<attr name="shared" format="reference"/></resources>')
        file_map = self.tmp / "file-map.txt"
        file_map.write_text(
            "com.xx.blbl.app-material %s\n" % aar
            + "com.xx.blbl.app-merge %s\n" % merged
            + "com.xx.blbl.app-src %s\n" % source,
            encoding="utf-8")

        out = self.tmp / "from-map"
        proc = run_tool("--src", source, "--out-dir", out,
                        "--library-res-file", file_map)
        self.assertEqual(proc.returncode, 0, proc.stderr)
        self.assertEqual(sorted(top_level_attrs(out / "values" / "attrs.xml")),
                         ["mergedOnly", "srcOnly"],
                         "only the AAR res dir owns attributes")

    def test_requires_a_library_owner(self):
        out = self.tmp / "no-libs"
        proc = run_tool("--src", self.src, "--out-dir", out)
        self.assertEqual(proc.returncode, 2)
        self.assertIn("no library resources", proc.stderr)
        self.assertFalse(out.exists(), "a rejected run must write nothing")

    def test_check_detects_drift_and_overwrite_is_guarded(self):
        out = self.tmp / "guarded"
        proc = run_tool("--src", self.src, "--out-dir", out,
                        "--library-res", self.lib)
        self.assertEqual(proc.returncode, 0, proc.stderr)

        check = run_tool("--src", self.src, "--out-dir", out,
                         "--library-res", self.lib, "--check")
        self.assertEqual(check.returncode, 0, check.stderr)

        (out / "values" / "strings.xml").write_text("<resources/>",
                                                    encoding="utf-8")
        stale = run_tool("--src", self.src, "--out-dir", out,
                         "--library-res", self.lib, "--check")
        self.assertEqual(stale.returncode, 1)
        self.assertIn("unexpected: values/strings.xml", stale.stderr)

        unowned = self.tmp / "unowned"
        write(unowned / "keep.txt", "do not delete")
        refused = run_tool("--src", self.src, "--out-dir", unowned,
                           "--library-res", self.lib)
        self.assertEqual(refused.returncode, 2)
        self.assertIn("not owned by this tool", refused.stderr)
        self.assertTrue((unowned / "keep.txt").exists())

        forced = run_tool("--src", self.src, "--out-dir", unowned,
                          "--library-res", self.lib, "--force")
        self.assertEqual(forced.returncode, 0, forced.stderr)
        self.assertFalse((unowned / "keep.txt").exists())


def style_names(path):
    root = ET.parse(path).getroot()
    return sorted(element.get("name") for element in root
                  if local(element.tag) == "style")


class StyleAndFileRules(unittest.TestCase):
    def setUp(self):
        (ROOT / "out").mkdir(exist_ok=True)
        self._tmp = tempfile.TemporaryDirectory(dir=str(ROOT / "out"))
        self.tmp = Path(self._tmp.name)
        self.src = self.tmp / "src"
        self.lib = self.tmp / "lib"
        write(self.src / "values" / "attrs.xml",
              '<resources><attr name="yt_icon" format="reference"/></resources>')
        write(self.lib / "values" / "attrs.xml",
              '<resources><attr name="libOwned" format="reference"/></resources>')

    def tearDown(self):
        self._tmp.cleanup()

    def stage(self, *extra):
        out = self.tmp / "staged"
        report = self.tmp / "report.json"
        proc = run_tool("--src", self.src, "--out-dir", out,
                        "--library-res", self.lib, "--report", report, *extra)
        self.assertEqual(proc.returncode, 0, proc.stderr)
        return out, json.loads(report.read_text(encoding="utf-8"))

    def test_drops_covered_styles_and_keeps_app_overrides(self):
        write(self.src / "values" / "styles.xml", """<?xml version="1.0" encoding="utf-8"?>
<resources>
    <style name="Base.Theme.Lib" parent="@style/Base.Theme.Lib.Bridge">
        <item name="android:colorAccent">@color/accent</item>
    </style>
    <style name="Base.Theme.Lib.Bridge" parent="android:Theme.Material">
        <item name="android:windowBackground">@color/bg</item>
    </style>
    <style name="Widget.Lib" parent="android:Widget">
        <item name="android:textSize">14dp</item>
    </style>
    <style name="Implicit.Child">
        <item name="android:textSize">12dp</item>
    </style>
    <style name="Implicit" parent="android:Widget"/>
    <style name="Widget.Lib.Extra" parent="Widget.Lib">
        <item name="android:textSize">14dp</item>
        <item name="android:textColor">#ffffff</item>
    </style>
    <style name="Widget.Lib.Changed" parent="Widget.Lib">
        <item name="android:textSize">16dp</item>
    </style>
    <style name="AppOnly" parent="Widget.Lib"/>
</resources>
""")
        write(self.lib / "values" / "values.xml", """<?xml version="1.0" encoding="utf-8"?>
<resources>
    <style name="Base.Theme.Lib" parent="Base.Theme.Lib.Bridge">
        <item name="android:colorAccent">@color/accent</item>
        <item name="android:contextPopupMenuStyle">@style/Popup</item>
    </style>
    <style name="Base.Theme.Lib.Bridge" parent="android:Theme.Material">
        <item name="android:windowBackground">@color/bg</item>
    </style>
    <style name="Widget.Lib" parent="android:Widget">
        <item name="android:textSize">14dp</item>
        <item name="android:textColor">#000000</item>
    </style>
    <style name="Implicit.Child" parent="Implicit">
        <item name="android:textSize">12dp</item>
        <item name="android:textColor">#000000</item>
    </style>
    <style name="Implicit" parent="android:Widget"/>
    <style name="Widget.Lib.Extra" parent="Widget.Lib">
        <item name="android:textSize">14dp</item>
    </style>
    <style name="Widget.Lib.Changed" parent="Widget.Lib">
        <item name="android:textSize">14dp</item>
    </style>
</resources>
""")

        out, report = self.stage()

        # Exact copy, lossy subset, dot-name parent and @style/ spelling are
        # covered; extra/changed items are app overrides.
        self.assertEqual(style_names(out / "values" / "styles.xml"),
                         ["AppOnly", "Widget.Lib.Changed", "Widget.Lib.Extra"])
        self.assertEqual(report["dropped_styles"],
                         {"values/styles.xml": ["Base.Theme.Lib",
                                                "Base.Theme.Lib.Bridge",
                                                "Implicit",
                                                "Implicit.Child",
                                                "Widget.Lib"]})
        self.assertEqual(report["style_overrides"],
                         {"values/styles.xml": ["Widget.Lib.Changed",
                                                "Widget.Lib.Extra"]})

    def test_config_specific_style_matches_its_own_library_bucket(self):
        write(self.src / "values" / "styles.xml",
              '<resources><style name="OnlyV24" parent="android:Widget"/></resources>')
        write(self.src / "values-hdpi" / "styles.xml",
              '<resources><style name="Widget.Drawer" parent="android:Widget">'
              '<item name="android:thumbOffset">18.66dp</item></style></resources>')
        write(self.src / "values-v24" / "styles.xml",
              '<resources><style name="Base.Theme.Lib" parent="android:Theme.Material"/></resources>')
        write(self.lib / "values" / "values.xml",
              '<resources>'
              '<style name="Widget.Drawer" parent="android:Widget">'
              '<item name="android:thumbOffset">18dp</item></style>'
              '<style name="Base.Theme.Lib" parent="android:Theme.Material"/>'
              '</resources>')
        write(self.lib / "values-hdpi-v4" / "values-hdpi-v4.xml",
              '<resources><style name="Widget.Drawer" parent="android:Widget">'
              '<item name="android:thumbOffset">18.66dp</item></style></resources>')
        write(self.lib / "values-v24" / "values-v24.xml",
              '<resources><style name="OnlyV24" parent="android:Widget"/></resources>')

        out, report = self.stage()

        # values-hdpi compares with the library's values-hdpi-v4, not its base.
        self.assertEqual(report["dropped_styles"],
                         {"values-hdpi/styles.xml": ["Widget.Drawer"],
                          "values-v24/styles.xml": ["Base.Theme.Lib"]})
        # A base app style is never dropped by a library-only values-vNN copy.
        self.assertIn("OnlyV24", style_names(out / "values" / "styles.xml"))

    def test_drops_equivalent_files_and_keeps_real_differences(self):
        write(self.src / "layout" / "same.xml", """<?xml version="1.0"?>
<!-- app copy -->
<FrameLayout xmlns:android="http://schemas.android.com/apk/res/android"
    android:id="@+id/root"
    android:layout_width="match_parent"
    android:layout_height="match_parent">
    <TextView android:id="@+id/label" android:text="hi"/>
</FrameLayout>
""")
        write(self.lib / "layout" / "same.xml", """<?xml version="1.0"?>
<FrameLayout
    android:layout_height="match_parent"
    xmlns:android="http://schemas.android.com/apk/res/android"
    android:layout_width="match_parent"
    android:id="@+id/root"
    xmlns:tools="http://schemas.android.com/tools"
    tools:ignore="MissingDefaultResource">
    <TextView android:text="hi" android:id="@+id/label"/>
</FrameLayout>
""")
        write(self.src / "layout" / "different.xml",
              '<TextView xmlns:android="http://schemas.android.com/apk/res/android" '
              'android:text="app"/>')
        write(self.lib / "layout" / "different.xml",
              '<TextView xmlns:android="http://schemas.android.com/apk/res/android" '
              'android:text="library"/>')
        write(self.src / "layout" / "extra-id.xml",
              '<FrameLayout xmlns:android="http://schemas.android.com/apk/res/android" '
              'android:id="@+id/appOnly"/>')
        write(self.lib / "layout" / "extra-id.xml",
              '<FrameLayout xmlns:android="http://schemas.android.com/apk/res/android"/>')
        write(self.src / "layout-land" / "fork.xml", "<FrameLayout/>")
        write(self.lib / "layout-land" / "fork.xml", "<FrameLayout/>")
        write(self.src / "drawable" / "same.png", b"\x89PNG\x00same")
        write(self.lib / "drawable" / "same.png", b"\x89PNG\x00same")
        write(self.src / "drawable" / "different.png", b"\x89PNG\x00app")
        write(self.lib / "drawable" / "different.png", b"\x89PNG\x00library")

        out, report = self.stage()

        self.assertEqual(report["dropped_files"],
                         ["drawable/same.png", "layout-land/fork.xml",
                          "layout/same.xml"])
        self.assertFalse((out / "layout" / "same.xml").exists())
        self.assertFalse((out / "layout-land" / "fork.xml").exists())
        for kept in ("layout/different.xml", "layout/extra-id.xml",
                     "drawable/different.png"):
            self.assertTrue((out / kept).exists(), kept)

    def test_keeps_duplicates_the_app_code_references_through_r(self):
        layout = ('<FrameLayout xmlns:android='
                  '"http://schemas.android.com/apk/res/android" />')
        write(self.src / "layout" / "same.xml", layout)
        write(self.lib / "layout" / "same.xml", layout)
        write(self.src / "layout" / "ids.xml",
              '<FrameLayout xmlns:android='
              '"http://schemas.android.com/apk/res/android" '
              'android:id="@+id/kept_id" />')
        write(self.lib / "layout" / "ids.xml", layout)
        write(self.src / "values" / "styles.xml",
              '<resources><style name="Theme.Lib" parent="android:Theme"/>'
              '</resources>')
        write(self.lib / "values" / "values.xml",
              '<resources><style name="Theme.Lib" parent="android:Theme"/>'
              '</resources>')
        write(self.tmp / "java" / "Refs.java",
              "class Refs { Object a = R.layout.same; Object b = R.id.kept_id;"
              " Object c = R.style.Theme_Lib; }")

        out, report = self.stage()

        self.assertEqual(report["dropped_files"], [])
        self.assertEqual(report["dropped_styles"], {})
        for kept in ("layout/same.xml", "layout/ids.xml",
                     "values/styles.xml"):
            self.assertTrue((out / kept).exists(), kept)

    def test_keeps_the_default_of_a_family_with_a_surviving_override(self):
        default = ('<FrameLayout xmlns:android='
                   '"http://schemas.android.com/apk/res/android" />')
        override = ('<FrameLayout xmlns:android='
                    '"http://schemas.android.com/apk/res/android" '
                    'android:layout_gravity="start" />')
        # The land copy is a real override, so the default must stay declared.
        write(self.src / "layout" / "snack.xml", default)
        write(self.lib / "layout" / "snack.xml", default)
        write(self.src / "layout-land" / "snack.xml", override)
        write(self.lib / "layout-land" / "snack.xml", default)
        # Both copies are library-owned, so the whole family goes.
        write(self.src / "layout" / "dialog.xml", default)
        write(self.lib / "layout" / "dialog.xml", default)
        write(self.src / "layout-land" / "dialog.xml", default)
        write(self.lib / "layout-land" / "dialog.xml", default)

        out, report = self.stage()

        self.assertEqual(report["dropped_files"],
                         ["layout-land/dialog.xml", "layout/dialog.xml"])
        self.assertTrue((out / "layout" / "snack.xml").is_file())
        self.assertTrue((out / "layout-land" / "snack.xml").is_file())
        self.assertFalse((out / "layout" / "dialog.xml").exists())


class CanonicalTree(unittest.TestCase):
    """End-to-end derivation of the real tree, when Gradle's map is available."""

    @classmethod
    def setUpClass(cls):
        if not FILE_MAP.is_file():
            raise unittest.SkipTest("Gradle file-map is not available; run a "
                                    "resource task first")
        (ROOT / "out").mkdir(exist_ok=True)
        cls._tmp = tempfile.TemporaryDirectory(dir=str(ROOT / "out"))
        cls.out = Path(cls._tmp.name) / "res"
        cls.report = Path(cls._tmp.name) / "report.json"
        cls.proc = run_tool("--out-dir", cls.out, "--library-res-file", FILE_MAP,
                            "--report", cls.report)
        if cls.proc.returncode != 0:
            cls._tmp.cleanup()
            raise AssertionError(cls.proc.stderr)

    @classmethod
    def tearDownClass(cls):
        cls._tmp.cleanup()

    def test_pinned_ids_are_gone_and_app_attrs_survive(self):
        self.assertFalse((self.out / "values" / "public.xml").exists())
        attrs = top_level_attrs(self.out / "values" / "attrs.xml")
        for owned in ("navigationMode", "badgeGravity", "actionBarSize",
                      "tintMode"):
            self.assertNotIn(owned, attrs, "AAR-owned attr kept: %s" % owned)
        self.assertIn("yt_icon", attrs)
        self.assertIn("YouTubeOverlay", [
            element.get("name") for element in ET.parse(
                self.out / "values" / "attrs.xml").getroot()
            if local(element.tag) == "declare-styleable"])

    def test_only_library_owned_duplicates_differ_from_canonical(self):
        canonical = ROOT / "src" / "tvcore" / "res"
        before = hashes(canonical)
        after = hashes(self.out)
        report = json.loads(self.report.read_text(encoding="utf-8"))
        dropped_styles = report["dropped_styles"]
        dropped_files = set(report["dropped_files"])

        before.pop("values/public.xml")
        before.pop("values/attrs.xml")
        after.pop("values/attrs.xml")

        self.assertEqual(set(before) - set(after), dropped_files,
                         "only library-owned duplicate files may be omitted")
        self.assertEqual(set(after) - set(before), set())
        for relative, payload in after.items():
            if relative in dropped_styles:
                self.assertNotEqual(payload, before[relative],
                                    "%s must have lost its app copies"
                                    % relative)
            else:
                self.assertEqual(payload, before[relative],
                                 "%s must stay byte-identical" % relative)

    def test_lint_cycle_styles_and_land_fork_are_library_owned(self):
        report = json.loads(self.report.read_text(encoding="utf-8"))
        expected = {
            "values/styles.xml": [
                "Base.V14.Theme.MaterialComponents",
                "Base.V14.Theme.MaterialComponents.Bridge",
                "Base.V14.Theme.MaterialComponents.Dialog",
                "Base.V14.Theme.MaterialComponents.Dialog.Bridge",
                "Base.V14.ThemeOverlay.MaterialComponents.MaterialAlertDialog",
            ],
            "values-v24/styles.xml": [
                "Base.V14.Theme.MaterialComponents",
                "Base.V14.Theme.MaterialComponents.Dialog",
                "Base.V14.Theme.MaterialComponents.Light",
                "Base.V14.Theme.MaterialComponents.Light.Dialog",
            ],
            "values-hdpi/styles.xml": [
                "Base.Widget.AppCompat.DrawerArrowToggle",
            ],
        }
        for relative, names in expected.items():
            self.assertTrue(set(names) <= set(report["dropped_styles"][relative]),
                            relative)
        self.assertIn("layout-land/material_clock_period_toggle_land.xml",
                      report["dropped_files"])
        self.assertIn("layout/material_clock_period_toggle.xml",
                      report["dropped_files"])


if __name__ == "__main__":
    unittest.main()
