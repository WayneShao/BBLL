"""Failure-path checks for the artifact and patch boundaries, with no device operations."""
import importlib.util
import json
from pathlib import Path
import subprocess
import sys
import tempfile
import unittest
import zipfile

ROOT = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ROOT / "scripts"))
from apk_utils import compare_entries, inspect_entries, replace_dex
spec = importlib.util.spec_from_file_location("patches", ROOT / "patches/apply.py")
patches = importlib.util.module_from_spec(spec)
spec.loader.exec_module(patches)


class ArtifactGuards(unittest.TestCase):
    def test_method_lookup_does_not_match_name_suffix(self):
        source = (".method public static install()V\n    .locals 0\n    return-void\n.end method\n"
                  ".method public static uninstall()V\n    .locals 1\n    return-void\n.end method\n")
        selected = patches.method(source, "install()V")
        self.assertIn(".locals 0", selected)
        self.assertNotIn("uninstall", selected)
        with self.assertRaisesRegex(ValueError, "found 0"):
            patches.method(source, "stall()V")

    def test_reject_wrong_apk_before_build(self):
        result = subprocess.run([sys.executable, str(ROOT / "scripts/build.py"), "--input", str(ROOT / "BBLL1.5.2.apk")], capture_output=True)
        self.assertNotEqual(result.returncode, 0)
        self.assertIn(b"Input APK hash mismatch", result.stderr)

    def test_added_deleted_changed_resource_rejected(self):
        with tempfile.TemporaryDirectory() as directory:
            base, changed = Path(directory) / "base.apk", Path(directory) / "changed.apk"
            with zipfile.ZipFile(base, "w") as out:
                out.writestr("resources.arsc", b"original")
                out.writestr("assets/kept", b"keep")
            for entries in [{"resources.arsc": b"changed", "assets/kept": b"keep"},
                            {"resources.arsc": b"original"},
                            {"resources.arsc": b"original", "assets/kept": b"keep", "assets/extra": b"x"}]:
                with zipfile.ZipFile(changed, "w") as out:
                    for name, data in entries.items(): out.writestr(name, data)
                with self.assertRaises(ValueError): compare_entries(base, changed, ["classes.dex"])

    def test_service_metadata_is_not_discarded_with_signatures(self):
        with tempfile.TemporaryDirectory() as directory:
            base, out = Path(directory) / "base.apk", Path(directory) / "out.apk"
            with zipfile.ZipFile(base, "w") as archive:
                archive.writestr("META-INF/MANIFEST.MF", b"signature")
                archive.writestr("META-INF/KEY.RSA", b"signature")
                archive.writestr("META-INF/services/provider", b"business")
            replace_dex(base, out, {})
            with zipfile.ZipFile(out) as archive:
                self.assertEqual(archive.namelist(), ["META-INF/services/provider"])
                self.assertEqual(archive.read(archive.namelist()[0]), b"business")

    def test_duplicate_dex_classes_rejected(self):
        with zipfile.ZipFile(ROOT / "bbll_cursor_v4_signed.apk") as apk:
            dex = apk.read("classes3.dex")
        with tempfile.TemporaryDirectory() as directory:
            bad = Path(directory) / "duplicate.apk"
            with zipfile.ZipFile(bad, "w") as apk:
                apk.writestr("classes.dex", dex); apk.writestr("classes2.dex", dex)
            with self.assertRaisesRegex(ValueError, "Duplicate class"):
                inspect_entries(bad)

    def test_idempotent_patch_and_reject_drift_without_partial_write(self):
        baseline = Path((ROOT / "_local/last-noop.txt").read_text()) / "tree"
        with tempfile.TemporaryDirectory() as directory:
            tree = Path(directory)
            for path in patches.EXPECTED:
                target = tree / path; target.parent.mkdir(parents=True, exist_ok=True)
                target.write_bytes((baseline / path).read_bytes())
            report = patches.apply(tree)
            before = {path: (tree / path).read_bytes() for path in patches.EXPECTED}
            self.assertEqual(report, patches.apply(tree))
            self.assertEqual(before, {path: (tree / path).read_bytes() for path in patches.EXPECTED})
            (tree / "bbll-patches.json").unlink()
            with self.assertRaisesRegex(ValueError, "Source identity mismatch"): patches.apply(tree)
            self.assertEqual(before, {path: (tree / path).read_bytes() for path in patches.EXPECTED})


if __name__ == "__main__": unittest.main()
