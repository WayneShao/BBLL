"""Offline unit tests for ``tools/verify_release_apks.py``.

No Android SDK, ``aapt2``, ``dexdump`` or real APK is required: these tests
exercise the pure logic CI relies on -- DEX marker scanning, the per-variant
manifest gate, source-tree isolation and the three-variant update metadata
schema.
"""
import importlib.util
import json
import tempfile
import unittest
from pathlib import Path


ROOT = Path(__file__).resolve().parents[1]
MODULE_PATH = ROOT / "tools" / "verify_release_apks.py"

_spec = importlib.util.spec_from_file_location("verify_release_apks", MODULE_PATH)
verify = importlib.util.module_from_spec(_spec)
_spec.loader.exec_module(verify)


def badging(pkg, version_code="136", version_name="1.5.14", min_sdk="21", label="BBLL"):
    return (
        f"package: name='{pkg}' versionCode='{version_code}' versionName='{version_name}' "
        "platformBuildVersionName='15' platformBuildVersionCode='35'\n"
        f"sdkVersion:'{min_sdk}'\n"
        "targetSdkVersion:'35'\n"
        f"application-label:'{label}'\n"
    )


def manifest_tree(
    variant,
    pkg,
    mercury=None,
    isspatial=None,
    window_container_id=None,
    with_provider=True,
):
    """Synthetic ``aapt2 dump xmltree`` output."""
    lines = [
        "N: android=http://schemas.android.com/apk/res/android (line=1)",
        "E: manifest (line=2)",
        "  E: meta-data (line=10)",
        '    A: http://schemas.android.com/apk/res/android:name(0x01010003)="com.xx.blbl.update.variant" (Raw: "com.xx.blbl.update.variant")',
        f'    A: http://schemas.android.com/apk/res/android:value(0x01010024)="{variant}" (Raw: "{variant}")',
    ]
    if mercury is not None:
        lines += [
            "  E: meta-data (line=12)",
            '    A: http://schemas.android.com/apk/res/android:name(0x01010003)="com.rayneo.mercury.app" (Raw: "com.rayneo.mercury.app")',
            (
                '    A: http://schemas.android.com/apk/res/android:value(0x01010024)="true" (Raw: "true")'
                if mercury
                else "    A: http://schemas.android.com/apk/res/android:value(0x01010024)=(type 0x12)0x0"
            ),
        ]
    if isspatial is not None:
        lines += [
            "  E: meta-data (line=14)",
            '    A: http://schemas.android.com/apk/res/android:name(0x01010003)="pico.spatial.isspatial" (Raw: "pico.spatial.isspatial")',
            (
                "    A: http://schemas.android.com/apk/res/android:value(0x01010024)=(type 0x12)0xffffffff"
                if isspatial
                else "    A: http://schemas.android.com/apk/res/android:value(0x01010024)=(type 0x12)0x0"
            ),
        ]
    if window_container_id is not None:
        lines += [
            "  E: meta-data (line=16)",
            '    A: http://schemas.android.com/apk/res/android:name(0x01010003)="pico.spatial.windowcontainer.id" (Raw: "pico.spatial.windowcontainer.id")',
            f'    A: http://schemas.android.com/apk/res/android:value(0x01010024)="{window_container_id}" (Raw: "{window_container_id}")',
        ]
    if with_provider:
        lines += [
            "  E: provider (line=40)",
            '    A: http://schemas.android.com/apk/res/android:name(0x01010003)="androidx.core.content.FileProvider" (Raw: "androidx.core.content.FileProvider")',
            f'    A: http://schemas.android.com/apk/res/android:authorities(0x01010018)="{pkg}.updates" (Raw: "{pkg}.updates")',
        ]
    return "\n".join(lines) + "\n"


class BadgingTest(unittest.TestCase):
    def test_tv_badging_is_accepted_with_exact_label_and_min_sdk(self):
        meta, problems = verify.parse_badging_metadata(
            badging("com.xx.blbl"), "com.xx.blbl", required_min_sdk=21
        )
        self.assertEqual(problems, [])
        self.assertEqual(
            meta,
            {
                "packageName": "com.xx.blbl",
                "versionName": "1.5.14",
                "versionCode": 136,
                "minSdk": 21,
            },
        )

    def test_pico_badging_requires_min_sdk_35_and_prefix_label(self):
        meta, problems = verify.parse_badging_metadata(
            badging("com.wayneshao.bbll.pico", min_sdk="35", label="BBLL PICO"),
            "com.wayneshao.bbll.pico",
            required_min_sdk=35,
            accepted_label_prefix="BBLL",
        )
        self.assertEqual(problems, [])
        self.assertEqual(meta["minSdk"], 35)
        self.assertEqual(meta["packageName"], "com.wayneshao.bbll.pico")

    def test_pico_with_tv_min_sdk_is_rejected(self):
        meta, problems = verify.parse_badging_metadata(
            badging("com.wayneshao.bbll.pico", min_sdk="21", label="BBLL"),
            "com.wayneshao.bbll.pico",
            required_min_sdk=35,
            accepted_label_prefix="BBLL",
        )
        self.assertIsNone(meta)
        self.assertTrue(any("minSdk 35" in p for p in problems), problems)

    def test_wrong_package_is_rejected(self):
        meta, problems = verify.parse_badging_metadata(
            badging("com.wayneshao.bbll"), "com.wayneshao.bbll.pico"
        )
        self.assertIsNone(meta)
        self.assertTrue(problems)

    def test_tv_label_remains_exact(self):
        meta, problems = verify.parse_badging_metadata(
            badging("com.xx.blbl", label="BBLL PICO"), "com.xx.blbl"
        )
        self.assertIsNone(meta)
        self.assertTrue(any("application-label" in p for p in problems))


class ManifestGateTest(unittest.TestCase):
    def test_tv_manifest_accepts_tv_only(self):
        tree = manifest_tree("tv", "com.xx.blbl")
        self.assertEqual(verify.check_update_manifest(tree, "tv", "com.xx.blbl"), [])

    def test_tv_manifest_rejects_pico_spatial_metadata(self):
        tree = manifest_tree("tv", "com.xx.blbl", isspatial=True)
        problems = verify.check_update_manifest(tree, "tv", "com.xx.blbl")
        self.assertTrue(any("pico.spatial.isspatial" in p for p in problems), problems)

    def test_rayneo_manifest_requires_mercury_and_rejects_pico(self):
        good = manifest_tree("rayneo", "com.wayneshao.bbll", mercury=True)
        self.assertEqual(verify.check_update_manifest(good, "rayneo", "com.wayneshao.bbll"), [])

        leaked = manifest_tree("rayneo", "com.wayneshao.bbll", mercury=True, isspatial=True)
        problems = verify.check_update_manifest(leaked, "rayneo", "com.wayneshao.bbll")
        self.assertTrue(any("pico.spatial.isspatial" in p for p in problems), problems)

        missing = manifest_tree("rayneo", "com.wayneshao.bbll", mercury=False)
        problems = verify.check_update_manifest(missing, "rayneo", "com.wayneshao.bbll")
        self.assertTrue(any("com.rayneo.mercury.app" in p for p in problems), problems)

    def test_pico_manifest_requires_isspatial_and_variant(self):
        good = manifest_tree(
            "pico",
            "com.wayneshao.bbll.pico",
            isspatial=True,
            window_container_id="bbll_main_window",
        )
        self.assertEqual(verify.check_update_manifest(good, "pico", "com.wayneshao.bbll.pico"), [])

        # PICO core-6.3.4 AAR declares android:value="1" which aapt2 emits as type 0x10 integer 0x1.
        int_one = good.replace("=(type 0x12)0xffffffff", "=(type 0x10)0x1")
        self.assertEqual(verify.check_update_manifest(int_one, "pico", "com.wayneshao.bbll.pico"), [])

        int_zero = good.replace("=(type 0x12)0xffffffff", "=(type 0x10)0x0")
        problems_zero = verify.check_update_manifest(int_zero, "pico", "com.wayneshao.bbll.pico")
        self.assertTrue(any("pico.spatial.isspatial" in p for p in problems_zero), problems_zero)

        missing = manifest_tree("pico", "com.wayneshao.bbll.pico", window_container_id="bbll_main_window")
        problems = verify.check_update_manifest(missing, "pico", "com.wayneshao.bbll.pico")
        self.assertTrue(any("pico.spatial.isspatial" in p for p in problems), problems)

        missing_container = manifest_tree("pico", "com.wayneshao.bbll.pico", isspatial=True)
        problems_container = verify.check_update_manifest(
            missing_container, "pico", "com.wayneshao.bbll.pico"
        )
        self.assertTrue(
            any("pico.spatial.windowcontainer.id" in p for p in problems_container),
            problems_container,
        )

        leaked_container = manifest_tree(
            "tv", "com.xx.blbl", window_container_id="bbll_main_window"
        )
        problems_leaked = verify.check_update_manifest(leaked_container, "tv", "com.xx.blbl")
        self.assertTrue(
            any("pico.spatial.windowcontainer.id" in p for p in problems_leaked),
            problems_leaked,
        )

        wrong_variant = manifest_tree(
            "tv", "com.wayneshao.bbll.pico", isspatial=True, window_container_id="bbll_main_window"
        )
        problems = verify.check_update_manifest(wrong_variant, "pico", "com.wayneshao.bbll.pico")
        self.assertTrue(any("update.variant" in p for p in problems), problems)

    def test_pico_manifest_rejects_rayneo_mercury(self):
        tree = manifest_tree(
            "pico",
            "com.wayneshao.bbll.pico",
            mercury=True,
            isspatial=True,
            window_container_id="bbll_main_window",
        )
        problems = verify.check_update_manifest(tree, "pico", "com.wayneshao.bbll.pico")
        self.assertTrue(any("com.rayneo.mercury.app" in p for p in problems), problems)

    def test_file_provider_authority_must_follow_package(self):
        tree = manifest_tree(
            "pico",
            "com.wayneshao.bbll.pico",
            isspatial=True,
            window_container_id="bbll_main_window",
            with_provider=False,
        )
        problems = verify.check_update_manifest(tree, "pico", "com.wayneshao.bbll.pico")
        self.assertTrue(any("FileProvider" in p for p in problems), problems)


class DEXMarkerGateTest(unittest.TestCase):
    def test_rayneo_with_pico_string_is_rejected(self):
        classes = {
            "Lcom/xx/blbl/rayneo/MainStereoRenderer;": [],
            "Lcom/xx/blbl/rayneo/RayNeoRuntime;": [],
        }
        problems, eye, pico = verify.check_variant_markers(
            "rayneo", classes, [b"...com.pico.spatial..."]
        )
        self.assertTrue(any("PICO" in p for p in problems), problems)
        self.assertGreater(len(pico), 0)
        self.assertIn("Lcom/xx/blbl/rayneo/RayNeoRuntime;", eye)

    def test_tv_with_pico_classes_is_rejected(self):
        classes = {"Lcom/xx/blbl/pico/PicoRuntime;": []}
        problems, _eye, pico = verify.check_variant_markers("tv", classes, [b"dex"])
        self.assertTrue(any("PICO" in p for p in problems), problems)
        self.assertEqual(pico, ["Lcom/xx/blbl/pico/PicoRuntime;"])

    def test_tv_with_stereo_classes_is_rejected(self):
        classes = {"Lcom/xx/blbl/rayneo/RayNeoRuntime;": []}
        problems, eye, _pico = verify.check_variant_markers("tv", classes, [b"dex"])
        self.assertTrue(any("stereo" in p for p in problems), problems)
        self.assertEqual(eye, ["Lcom/xx/blbl/rayneo/RayNeoRuntime;"])

    def test_pico_requires_runtime_and_spatial_classes_without_rayneo(self):
        classes = {
            "Lcom/xx/blbl/pico/PicoRuntime;": [],
            "Lcom/pico/spatial/ui/Platform;": [],
        }
        problems, eye, pico = verify.check_variant_markers("pico", classes, [b"dex"])
        self.assertEqual(problems, [])
        self.assertEqual(eye, [])
        self.assertGreaterEqual(len(pico), 2)

    def test_pico_without_spatial_classes_is_rejected(self):
        classes = {"Lcom/xx/blbl/pico/PicoRuntime;": []}
        problems, _eye, _pico = verify.check_variant_markers("pico", classes, [b"dex"])
        self.assertTrue(any("com.pico.spatial" in p for p in problems), problems)

    def test_pico_with_rayneo_classes_is_rejected(self):
        classes = {
            "Lcom/xx/blbl/pico/PicoRuntime;": [],
            "Lcom/pico/spatial/ui/Platform;": [],
            "Lcom/xx/blbl/rayneo/RayNeoRuntime;": [],
        }
        problems, eye, _pico = verify.check_variant_markers("pico", classes, [b"dex"])
        self.assertTrue(any("RayNeo" in p or "stereo" in p for p in problems), problems)
        self.assertIn("Lcom/xx/blbl/rayneo/RayNeoRuntime;", eye)


class PresentationSourceTreeTest(unittest.TestCase):
    def _root(self, tmp):
        return Path(tmp)

    def _write(self, root, rel, text=""):
        path = root / rel
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_text(text, encoding="utf8")

    def _clean_tree(self, root):
        self._write(root, "src/tv/java/com/xx/blbl/platform/Presentation.java", "package com.xx.blbl.platform;")
        self._write(root, "src/rayneo/java/com/xx/blbl/platform/Presentation.java", "package com.xx.blbl.platform;")
        self._write(root, "src/tvcore/kotlin/com/xx/blbl/platform/Bridge.kt", "package com.xx.blbl.platform")
        self._write(
            root,
            "src/pico/java/com/xx/blbl/platform/Presentation.java",
            "package com.xx.blbl.platform;\nimport com.xx.blbl.pico.PicoPreferences;",
        )

    def test_clean_three_variant_tree_passes(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = self._root(tmp)
            self._clean_tree(root)
            self.assertEqual(
                verify.check_presentation_source_tree(root, pico_requested=True), []
            )

    def test_tv_and_rayneo_reject_pico_references(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = self._root(tmp)
            self._clean_tree(root)
            self._write(root, "src/tv/java/A.java", "// com.pico.spatial leak")
            self._write(root, "src/rayneo/java/B.java", "// com.xx.blbl.pico leak")
            problems = verify.check_presentation_source_tree(root, pico_requested=True)
            self.assertEqual(len(problems), 2, problems)
            self.assertTrue(any("src/tv" in p for p in problems), problems)
            self.assertTrue(any("src/rayneo" in p for p in problems), problems)

    def test_pico_rejects_rayneo_references(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = self._root(tmp)
            self._clean_tree(root)
            self._write(root, "src/pico/java/C.java", "import com.rayneo.mercury.app.Foo;")
            self._write(root, "src/pico/java/D.java", "// MirrorLayout")
            problems = verify.check_presentation_source_tree(root, pico_requested=True)
            self.assertEqual(len(problems), 2, problems)
            self.assertTrue(all("src/pico" in p for p in problems), problems)

    def test_tvcore_must_not_import_pico_directly(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = self._root(tmp)
            self._clean_tree(root)
            self._write(
                root,
                "src/tvcore/java/Direct.java",
                "import com.xx.blbl.pico.PicoPreferences;",
            )
            self._write(
                root,
                "src/tvcore/kotlin/Direct2.kt",
                "import com.pico.spatial.ui.Platform",
            )
            problems = verify.check_presentation_source_tree(root, pico_requested=True)
            self.assertEqual(len(problems), 2, problems)
            self.assertTrue(all("Presentation facade" in p for p in problems), problems)

    def test_missing_pico_tree_only_fails_when_pico_requested(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = self._root(tmp)
            self._write(root, "src/tv/java/A.java", "package a;")
            self._write(root, "src/rayneo/java/B.java", "package b;")
            self.assertEqual(
                verify.check_presentation_source_tree(root, pico_requested=False), []
            )
            problems = verify.check_presentation_source_tree(root, pico_requested=True)
            self.assertEqual(len(problems), 1, problems)
            self.assertIn("src/pico", problems[0])


def variant_metadata(pico_min_sdk=35):
    return {
        "tv": {
            "asset": "BBLL-tv-release.apk",
            "packageName": "com.xx.blbl",
            "versionName": "1.5.14",
            "versionCode": 136,
            "sha256": "a" * 64,
            "size": 101,
            "minSdk": 21,
        },
        "rayneo": {
            "asset": "BBLL-rayneo-release.apk",
            "packageName": "com.wayneshao.bbll",
            "versionName": "1.5.14",
            "versionCode": 136,
            "sha256": "b" * 64,
            "size": 202,
            "minSdk": 21,
        },
        "pico": {
            "asset": "BBLL-pico-release.apk",
            "packageName": "com.wayneshao.bbll.pico",
            "versionName": "1.5.14",
            "versionCode": 136,
            "sha256": "c" * 64,
            "size": 303,
            "minSdk": pico_min_sdk,
        },
    }


class UpdateMetadataTest(unittest.TestCase):
    # Fields AppUpdates.kt requires in every variant entry.
    REQUIRED_CLIENT_FIELDS = ("packageName", "versionName", "versionCode", "minSdk")

    def test_three_variant_schema_keeps_client_compatibility(self):
        payload = verify.build_update_metadata(
            variant_metadata(), ("tv", "rayneo", "pico")
        )
        self.assertEqual(payload["schema"], 1)
        self.assertEqual(payload["minSdk"], 21)  # top-level stays TV's minSdk
        variants = payload["variants"]
        self.assertEqual(set(variants), {"tv", "rayneo", "pico"})

        for flavor, expected in (
            ("tv", ("com.xx.blbl", 21, "BBLL-tv-release.apk")),
            ("rayneo", ("com.wayneshao.bbll", 21, "BBLL-rayneo-release.apk")),
            ("pico", ("com.wayneshao.bbll.pico", 35, "BBLL-pico-release.apk")),
        ):
            entry = variants[flavor]
            for field in self.REQUIRED_CLIENT_FIELDS:
                self.assertIn(field, entry)
            self.assertEqual(entry["packageName"], expected[0])
            self.assertEqual(entry["minSdk"], expected[1])
            self.assertEqual(entry["asset"], expected[2])
            self.assertRegex(entry["sha256"], r"^[0-9a-f]{64}$")
            self.assertGreater(entry["size"], 0)
            self.assertIsInstance(entry["versionCode"], int)
            self.assertIsInstance(entry["versionName"], str)

        # The payload must survive the exact <!-- bbll-update ... --> round trip.
        encoded = f"<!-- bbll-update {json.dumps(payload, separators=(',', ':'))} -->"
        body = json.loads(encoded[len("<!-- bbll-update "): -len(" -->")])
        self.assertEqual(body["variants"]["pico"]["minSdk"], 35)

    def test_two_variant_metadata_is_unchanged_for_legacy_callers(self):
        payload = verify.build_update_metadata(variant_metadata(), ("tv", "rayneo"))
        self.assertEqual(set(payload["variants"]), {"tv", "rayneo"})
        self.assertEqual(payload["minSdk"], 21)

    def test_version_consistency_rejects_pico_mismatch(self):
        meta = variant_metadata()
        meta["pico"]["versionCode"] = 137
        problems = verify.check_version_consistency(meta, ["tv", "rayneo", "pico"])
        self.assertTrue(any("versionCode" in p for p in problems), problems)

    def test_version_consistency_passes_for_matching_variants(self):
        self.assertEqual(
            verify.check_version_consistency(variant_metadata(), ["tv", "rayneo", "pico"]),
            [],
        )


class ArgumentParserTest(unittest.TestCase):
    def test_pico_flag_is_optional(self):
        args = verify.build_parser().parse_args(
            ["--tv-apk", "tv.apk", "--rayneo-apk", "rayneo.apk"]
        )
        self.assertEqual(args.tv_apk, "tv.apk")
        self.assertEqual(args.rayneo_apk, "rayneo.apk")
        self.assertIsNone(args.pico_apk)

    def test_short_variant_flags_and_pico_are_accepted(self):
        args = verify.build_parser().parse_args(
            ["--tv", "tv.apk", "--rayneo", "rayneo.apk", "--pico", "pico.apk"]
        )
        self.assertEqual(args.tv_apk, "tv.apk")
        self.assertEqual(args.rayneo_apk, "rayneo.apk")
        self.assertEqual(args.pico_apk, "pico.apk")

    def test_pico_apk_alias_is_accepted(self):
        args = verify.build_parser().parse_args(["--pico-apk", "pico.apk"])
        self.assertEqual(args.pico_apk, "pico.apk")


if __name__ == "__main__":
    unittest.main()
