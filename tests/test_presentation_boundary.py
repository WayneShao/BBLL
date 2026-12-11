"""Ensure all three flavours use one business/UI tree; each owns only presentation."""
import re
import unittest
from pathlib import Path


ROOT = Path(__file__).resolve().parents[1]
UI = ROOT / 'src/tvcore/java/com/xx/blbl/ui'
FLAVOURS = ('tv', 'rayneo', 'pico')
TEXT_SUFFIXES = ('.java', '.kt', '.xml')


def presentation_path(flavour):
    return ROOT / f'src/{flavour}/java/com/xx/blbl/platform/Presentation.java'


def text_sources(base):
    for path in sorted(base.rglob('*')):
        if path.is_file() and path.suffix.lower() in TEXT_SUFFIXES:
            yield path


class PresentationBoundary(unittest.TestCase):
    def test_three_flavours_define_the_same_android_only_boundary(self):
        signatures = []
        for flavour in FLAVOURS:
            src = presentation_path(flavour)
            self.assertTrue(src.is_file(), str(src))
            text = src.read_text(encoding='utf8')
            signatures.append(sorted(re.findall(r'public static (\w+ \w+\([^)]*\))', text)))
            self.assertNotIn('androidx.appcompat.app.k', text)
        self.assertGreater(len(signatures[0]), 0)
        self.assertEqual(signatures[0], signatures[1])
        self.assertEqual(signatures[1], signatures[2])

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
        tv_src = presentation_path('tv')
        self.assertNotIn('com.xx.blbl.rayneo', tv_src.read_text(encoding='utf8'))
        self.assertNotIn('com.xx.blbl.pico', tv_src.read_text(encoding='utf8'))

    def test_tv_tree_never_references_pico_presentation(self):
        for base in (ROOT / 'src/tv', ROOT / 'src/tvcore'):
            for src in text_sources(base):
                text = src.read_text(encoding='utf8')
                for token in ('com.xx.blbl.pico', 'com.pico.spatial'):
                    self.assertNotIn(token, text, msg=str(src))

    def test_rayneo_tree_never_references_pico_presentation(self):
        for src in text_sources(ROOT / 'src/rayneo'):
            text = src.read_text(encoding='utf8')
            for token in ('com.xx.blbl.pico', 'com.pico.spatial'):
                self.assertNotIn(token, text, msg=str(src))

    def test_pico_tree_never_references_rayneo_presentation(self):
        base = ROOT / 'src/pico'
        self.assertTrue(base.is_dir(), str(base))
        for src in text_sources(base):
            text = src.read_text(encoding='utf8')
            for token in ('com.xx.blbl.rayneo', 'com.rayneo.', 'MirrorLayout', 'RayNeoX3'):
                self.assertNotIn(token, text, msg=str(src))

    def test_pico_runtime_classes_survive_release_shrinking(self):
        rules = (ROOT / 'pico-presentation/consumer-rules.pro').read_text(encoding='utf8')
        for klass in (
            'PicoRuntime',
            'PicoFollowBridge',
            'PicoFollowStageKt',
            'PicoSettings',
            'PicoPreferences',
            'PicoFollowHost',
        ):
            self.assertIn(f'com.xx.blbl.pico.{klass}', rules)


if __name__ == '__main__':
    unittest.main()
