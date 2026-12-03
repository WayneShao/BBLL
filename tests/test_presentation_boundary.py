"""Ensure both flavours use one business/UI tree; each owns only presentation."""
import re
import unittest
from pathlib import Path


ROOT = Path(__file__).resolve().parents[1]
UI = ROOT / 'src/tvcore/java/com/xx/blbl/ui'


class PresentationBoundary(unittest.TestCase):
    def test_both_flavours_define_the_same_android_only_boundary(self):
        signatures = []
        for flavour in ('tv', 'rayneo'):
            src = ROOT / f'src/{flavour}/java/com/xx/blbl/platform/Presentation.java'
            self.assertTrue(src.is_file(), str(src))
            text = src.read_text(encoding='utf8')
            signatures.append(sorted(re.findall(r'public static (\w+ \w+\([^)]*\))', text)))
            self.assertNotIn('androidx.appcompat.app.k', text)
        self.assertGreater(len(signatures[0]), 0)
        self.assertEqual(*signatures)

    def test_dialog_builders_cannot_silently_bypass_the_flavour(self):
        count = 0
        for src in UI.rglob('*.java'):
            text = src.read_text(encoding='utf8')
            names = set(re.findall(r'androidx\.appcompat\.app\.k\s+(\w+)\s*=', text))
            for name in names:
                self.assertNotRegex(text, rf'\b{re.escape(name)}\.c\(\);', msg=str(src))
            count += text.count('Presentation.show(')
        self.assertGreaterEqual(count, 35)  # known windows in the 1.5.2 release

    def test_main_window_hooks_are_unique_and_tv_has_no_device_dependency(self):
        text = (UI / 'MainActivity.java').read_text(encoding='utf8')
        for call in ('attach(this)', 'pause(this, true)', 'pause(this, false)', 'destroy(this)'):
            self.assertEqual(text.count('Presentation.' + call), 1, call)
        tv_src = ROOT / 'src/tv/java/com/xx/blbl/platform/Presentation.java'
        self.assertNotIn('com.xx.blbl.rayneo', tv_src.read_text(encoding='utf8'))


if __name__ == '__main__':
    unittest.main()
