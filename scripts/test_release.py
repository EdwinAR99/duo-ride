import hashlib
import json
import tempfile
import unittest
from pathlib import Path

import release


class ReleaseTest(unittest.TestCase):
    def setUp(self):
        folder = tempfile.TemporaryDirectory()
        self.addCleanup(folder.cleanup)
        self.root = Path(folder.name)
        (self.root / "app").mkdir()
        (self.root / "novedades").mkdir()
        (self.root / "app/build.gradle.kts").write_text(
            'defaultConfig {\n        versionCode = 10\n        versionName = "0.8.0"\n}\n', encoding="utf-8")
        self.notes = self.root / "novedades/0.8.0.txt"
        self.notes.write_text("Añade actualizaciones\n", encoding="utf-8")
        self.notes_en = self.root / "novedades/0.8.0.en.txt"
        self.notes_en.write_text("Adds updates\n", encoding="utf-8")

    def previous(self, code):
        path = self.root / "previous.json"
        path.write_text(json.dumps({"versionCode": code}), encoding="utf-8")
        return path

    def rejects(self, message, *args):
        with self.assertRaises(SystemExit) as error:
            release.check(*args, root=self.root)
        for part in message:
            self.assertIn(part, str(error.exception))

    def test_accepts_a_valid_release(self):
        release.check("v0.8.0", root=self.root)
        release.check("v0.8.0", self.previous(9), root=self.root)

    def test_rejects_another_tag(self):
        self.rejects(["v0.8.1", "0.8.0"], "v0.8.1")

    def test_rejects_a_code_that_does_not_grow(self):
        self.rejects(["10"], "v0.8.0", self.previous(10))
        self.rejects(["10", "11"], "v0.8.0", self.previous(11))

    def test_rejects_missing_notes(self):
        self.notes.write_text(" \n", encoding="utf-8")
        self.rejects(["novedades/0.8.0.txt"], "v0.8.0")
        self.notes.unlink()
        self.rejects(["novedades/0.8.0.txt"], "v0.8.0")

    def test_rejects_missing_english_notes(self):
        self.notes_en.write_text("\n", encoding="utf-8")
        self.rejects(["novedades/0.8.0.en.txt"], "v0.8.0")
        self.notes_en.unlink()
        self.rejects(["novedades/0.8.0.en.txt"], "v0.8.0")

    def test_manifest(self):
        apk, out = self.root / "a.apk", self.root / "version.json"
        apk.write_bytes(b"abc")
        release.manifest(apk, out, root=self.root)
        self.assertEqual(json.loads(out.read_text(encoding="utf-8")), {
            "versionCode": 10, "versionName": "0.8.0", "size": 3,
            "sha256": hashlib.sha256(b"abc").hexdigest(), "notes": "Añade actualizaciones",
            "notes_en": "Adds updates",
        })

    def test_reads_the_real_project(self):
        code, name = release.app_version()
        self.assertGreater(code, 0)
        self.assertRegex(name, r"^\d+\.\d+\.\d+$")


if __name__ == "__main__":
    unittest.main()
