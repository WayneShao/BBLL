"""Identity rewrite boundaries against the pinned compiled APK; no device commands."""
from pathlib import Path
import sys
import unittest
import zipfile

ROOT = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ROOT / "patches"))
from package_identity import chunks, manifest_identity, resource_identity


class PackageIdentity(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        with zipfile.ZipFile(ROOT / "bbll_cursor_v4_signed.apk") as apk:
            cls.xml = apk.read("AndroidManifest.xml")
            cls.resources = apk.read("resources.arsc")

    def test_manifest_keeps_nodes_indices_and_component_classes(self):
        renamed = manifest_identity(self.xml, "com.xx.blbl", "com.wayneshao.bbll")
        before = next(c for c in chunks(self.xml, 8) if c[1] == 1)
        after = next(c for c in chunks(renamed, 8) if c[1] == 1)
        self.assertEqual(self.xml[before[0] + before[3]:], renamed[after[0] + after[3]:])
        self.assertIn("com.xx.blbl.ui.MainActivity".encode("utf-16le"), renamed)
        self.assertIn("com.wayneshao.bbll.firebaseinitprovider".encode("utf-16le"), renamed)
        self.assertEqual(renamed, manifest_identity(renamed, "com.xx.blbl", "com.wayneshao.bbll"))

    def test_resource_ids_and_payloads_unchanged(self):
        renamed = resource_identity(self.resources, "com.xx.blbl", "com.wayneshao.bbll")
        at = next(c[0] for c in chunks(self.resources, 12) if c[1] == 0x200) + 12
        self.assertEqual(self.resources[:at], renamed[:at])
        self.assertEqual(self.resources[at + 256:], renamed[at + 256:])
        self.assertEqual(renamed, resource_identity(renamed, "com.xx.blbl", "com.wayneshao.bbll"))

    def test_wrong_identity_fails(self):
        for data, rewrite in [(self.xml, manifest_identity), (self.resources, resource_identity)]:
            with self.assertRaises(ValueError): rewrite(data, "wrong.input", "com.wayneshao.bbll")


if __name__ == "__main__": unittest.main()
