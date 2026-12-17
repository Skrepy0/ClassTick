"""Exercise the installed bundle from an unrelated directory, without app source."""

from pathlib import Path
import subprocess
import sys
import tempfile
import unittest
import zipfile
import json

from test_validate_classtable import fixture


SKILL = Path(__file__).resolve().parents[1]
ARCHIVE = SKILL.parent / "generate-classtable.zip"
RUNTIME_FILES = (
    "SKILL.md",
    "references/format.md",
    "scripts/validate_classtable.py",
)


class PortablePackageTests(unittest.TestCase):
    def test_archive_contains_only_current_runtime_files(self):
        self.assertTrue(ARCHIVE.is_file(), "Portable skill archive has not been built")
        with zipfile.ZipFile(ARCHIVE) as bundle:
            self.assertEqual(
                sorted("generate-classtable/" + name for name in RUNTIME_FILES),
                sorted(bundle.namelist()),
            )
            for name in RUNTIME_FILES:
                self.assertEqual(
                    (SKILL / name).read_bytes(),
                    bundle.read("generate-classtable/" + name),
                    "The installed bundle is stale: " + name,
                )

    def test_installed_validator_runs_without_project_or_dependencies(self):
        self.assertTrue(ARCHIVE.is_file(), "Portable skill archive has not been built")
        with tempfile.TemporaryDirectory() as temporary:
            isolated = Path(temporary)
            with zipfile.ZipFile(ARCHIVE) as bundle:
                bundle.extractall(isolated / "agent skills")
            installed = isolated / "agent skills" / "generate-classtable"
            self.assertTrue((installed / "references" / "format.md").is_file())
            timetable = isolated / "timetable.json"
            timetable.write_text(json.dumps(fixture(), ensure_ascii=False), encoding="utf-8")
            result = subprocess.run(
                [
                    sys.executable, "-I", "-S", str(installed / "scripts" / "validate_classtable.py"),
                    str(timetable),
                ],
                cwd=isolated,
                capture_output=True,
            )
            self.assertEqual(0, result.returncode, result.stderr)
            self.assertIn(b"VALID", result.stdout)
            invalid = fixture()
            del invalid["timetable"]["startDate"]
            timetable.write_text(json.dumps(invalid), encoding="utf-8")
            result = subprocess.run(
                [
                    sys.executable, "-I", "-S", str(installed / "scripts" / "validate_classtable.py"),
                    str(timetable),
                ],
                cwd=isolated,
                capture_output=True,
            )
            self.assertEqual(1, result.returncode, result.stderr)
            self.assertIn(b"startDate", result.stderr)


if __name__ == "__main__":
    unittest.main()
