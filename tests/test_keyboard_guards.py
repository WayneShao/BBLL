import hashlib
import importlib.util
import json
from pathlib import Path
import shutil
import sys
import tempfile
import unittest
import zipfile

ROOT = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ROOT / "scripts"))
from apk_utils import compare_entries, replace_dex


def module(name):
    spec = importlib.util.spec_from_file_location(name, ROOT / "patches" / (name + ".py"))
    value = importlib.util.module_from_spec(spec); spec.loader.exec_module(value); return value


class KeyboardGuards(unittest.TestCase):
    def test_patch_idempotence_and_original_t9_business_methods(self):
        patch = module("keyboard"); baseline = Path((ROOT / "_local/last-noop.txt").read_text()) / "tree"
        with tempfile.TemporaryDirectory() as folder:
            tree = Path(folder)
            for name in patch.EXPECTED:
                target = tree / name; target.parent.mkdir(parents=True, exist_ok=True); shutil.copyfile(baseline / name, target)
            t9 = tree / "smali/com/xx/blbl/ui/fragment/main/J.smali"; before = t9.read_text(encoding="utf-8")
            report = patch.apply(tree); self.assertEqual(report, patch.apply(tree)); after = t9.read_text(encoding="utf-8")
            for signature in ["k0()V", "l0()V", "m0(Ljava/lang/String;)V", "o0()V"]:
                self.assertEqual(patch.method(before, signature), patch.method(after, signature))

    def test_wrong_widget_fails_before_any_write(self):
        patch = module("keyboard"); baseline = Path((ROOT / "_local/last-noop.txt").read_text()) / "tree"
        with tempfile.TemporaryDirectory() as folder:
            tree = Path(folder)
            for name in patch.EXPECTED:
                target = tree / name; target.parent.mkdir(parents=True, exist_ok=True); shutil.copyfile(baseline / name, target)
            last = tree / list(patch.EXPECTED)[-1]; last.write_bytes(last.read_bytes() + b"\n# version drift")
            before = {name: (tree / name).read_bytes() for name in patch.EXPECTED}
            with self.assertRaisesRegex(ValueError, "hash mismatch"): patch.apply(tree)
            self.assertEqual(before, {name: (tree / name).read_bytes() for name in patch.EXPECTED})

    def test_record_audio_patch_is_idempotent_and_leaves_resources_alone(self):
        patch = module("audio_permission")
        with zipfile.ZipFile(ROOT / "bbll_cursor_v4_signed.apk") as apk: before = apk.read("AndroidManifest.xml")
        after = patch.add_record_audio(before); self.assertNotEqual(before, after); self.assertEqual(after, patch.add_record_audio(after))
        self.assertIn("android.permission.RECORD_AUDIO".encode("utf-16le"), after)

    def test_added_native_library_requires_expected_hash_and_stored_entry(self):
        with tempfile.TemporaryDirectory() as folder:
            base = Path(folder) / "base.apk"; out = Path(folder) / "out.apk"
            with zipfile.ZipFile(base, "w") as z: z.writestr("assets/business", b"unchanged")
            additions = {"lib/arm64-v8a/libexample.so": b"native"}; replace_dex(base, out, {}, additions)
            expected = {n: hashlib.sha256(v).hexdigest() for n, v in additions.items()}
            result = compare_entries(base, out, [], expected); self.assertEqual(1, result["preserved_payload_entries"])
            with self.assertRaises(ValueError): compare_entries(base, out, [])
            with self.assertRaisesRegex(ValueError, "hash mismatch"): compare_entries(base, out, [], {next(iter(expected)): "wrong"})

    def test_reusable_module_has_no_bbll_business_dependency(self):
        for path in (ROOT / "src/embedded-input").rglob("*.java"):
            text = path.read_text(encoding="utf-8")
            self.assertNotIn("com.xx.blbl", text, str(path)); self.assertNotIn("0x7f0a", text, str(path))


if __name__ == "__main__": unittest.main()
