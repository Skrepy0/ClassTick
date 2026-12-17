"""Contract tests. All course data here is synthetic test data, not a real timetable."""

import copy
import importlib.util
import json
from pathlib import Path
import subprocess
import sys
import tempfile
import unittest


ROOT = Path(__file__).resolve().parents[1]
SCRIPT = ROOT / "scripts" / "validate_classtable.py"


def fixture():
    return {
        "schemaVersion": 2,
        "timetable": {
            "name": "测试课表",
            "startDate": "2026-09-07",
            "totalWeeks": 4,
            "preset": {
                "name": "测试作息",
                "totalWeeks": 4,
                "periods": [
                    {"number": 1, "startTime": "08:00", "endTime": "08:45"},
                    {"number": 2, "startTime": "08:55", "endTime": "09:40"},
                ],
            },
            "courses": [
                {
                    "name": "测试数学",
                    "color": "#123456",
                    "meetings": [
                        {
                            "dayOfWeek": 1,
                            "mode": "PERIODS",
                            "startPeriod": 1,
                            "endPeriod": 2,
                            "weeks": [1, 3],
                        },
                        {
                            "dayOfWeek": 5,
                            "mode": "CLOCK_RANGE",
                            "startTime": "14:00",
                            "endTime": "15:30",
                            "weeks": [2, 4],
                        },
                    ],
                }
            ],
        },
    }


class ContractTests(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.validator = None
        if SCRIPT.exists():
            spec = importlib.util.spec_from_file_location("classtable_validator", SCRIPT)
            cls.validator = importlib.util.module_from_spec(spec)
            spec.loader.exec_module(cls.validator)

    def check(self, data):
        self.assertIsNotNone(self.validator, "The standalone timetable validator is missing")
        return self.validator.validate(data)

    def test_accepts_both_supported_meeting_modes(self):
        self.assertEqual([], self.check(fixture()))

    def test_accepts_confirmed_empty_optional_fields_and_exporter_nulls(self):
        data = fixture()
        table = data["timetable"]
        table.update(description=None, accentColor=None, iconKey=None, weekStartDay=7)
        course = table["courses"][0]
        course.update(credit=None, category=None, defaultTeacher=None, defaultLocation=None, remarks=None)
        course["meetings"][0].update(startTime=None, endTime=None, teacher=None)
        course["meetings"][1].update(startPeriod=None, endPeriod=None)
        self.assertEqual([], self.check(data))

    def test_rejects_missing_required_fields_at_every_level(self):
        for path in [
            ("schemaVersion",),
            ("timetable", "name"),
            ("timetable", "startDate"),
            ("timetable", "totalWeeks"),
            ("timetable", "preset"),
            ("timetable", "preset", "periods"),
            ("timetable", "courses", 0, "color"),
            ("timetable", "courses", 0, "meetings", 0, "weeks"),
        ]:
            with self.subTest(path=path):
                data = fixture()
                node = data
                for key in path[:-1]:
                    node = node[key]
                del node[path[-1]]
                self.assertTrue(self.check(data))

    def test_rejects_invalid_academic_and_display_values(self):
        cases = [
            ("startDate", "2026-09-08"),
            ("startDate", "2026-02-30"),
            ("startDate", "20260907"),
            ("totalWeeks", 0),
            ("totalWeeks", 53),
            ("totalWeeks", True),
            ("totalWeeks", "4"),
            ("weekStartDay", 8),
            ("name", " "),
            ("name", "测" * 81),
        ]
        for key, value in cases:
            with self.subTest(key=key, value=value):
                data = fixture()
                data["timetable"][key] = value
                self.assertTrue(self.check(data))

    def test_rejects_preset_mismatch_gaps_and_invalid_clocks(self):
        mutations = [
            lambda p: p.update(totalWeeks=5),
            lambda p: p.update(periods=[]),
            lambda p: p["periods"][1].update(number=3),
            lambda p: p["periods"][0].update(startTime="8:00"),
            lambda p: p["periods"][0].update(endTime="24:00"),
            lambda p: p["periods"][0].update(endTime="07:45"),
        ]
        for index, mutate in enumerate(mutations):
            with self.subTest(index=index):
                data = fixture()
                mutate(data["timetable"]["preset"])
                self.assertTrue(self.check(data))

    def test_rejects_invalid_course_data(self):
        for key, value in [
            ("name", ""),
            ("name", "😀" * 61),
            ("color", "#123"),
            ("color", "blue"),
            ("credit", -1),
            ("credit", float("inf")),
            ("credit", 10 ** 400),
            ("credit", True),
            ("defaultTeacher", 123),
            ("meetings", []),
        ]:
            with self.subTest(key=key):
                data = fixture()
                data["timetable"]["courses"][0][key] = value
                self.assertTrue(self.check(data))

    def test_rejects_ambiguous_or_invalid_meetings(self):
        for patch in [
            {"dayOfWeek": 0},
            {"dayOfWeek": True},
            {"mode": "periods"},
            {"startPeriod": 0},
            {"endPeriod": 3},
            {"startPeriod": 2, "endPeriod": 1},
            {"startTime": "08:00"},
            {"weeks": []},
            {"weeks": [1, 1]},
            {"weeks": [0]},
            {"weeks": [5]},
            {"weeks": [1.5]},
            {"weeks": [True]},
            {"weeks": ["1"]},
        ]:
            with self.subTest(patch=patch):
                data = fixture()
                data["timetable"]["courses"][0]["meetings"][0].update(patch)
                self.assertTrue(self.check(data))

    def test_rejects_clock_ranges_crossing_midnight_and_mixed_modes(self):
        for patch in [
            {"startTime": "23:00", "endTime": "01:00"},
            {"endTime": "14:00"},
            {"endTime": "25:00"},
            {"startPeriod": 1},
        ]:
            with self.subTest(patch=patch):
                data = fixture()
                data["timetable"]["courses"][0]["meetings"][1].update(patch)
                self.assertTrue(self.check(data))

    def test_rejects_wrong_shapes_and_unknown_ignored_fields(self):
        cases = [None, [], {}, {"schemaVersion": 1, "timetable": {}}]
        for data in cases:
            with self.subTest(data=data):
                self.assertTrue(self.check(data))
        data = fixture()
        data["timetable"]["courses"][0]["weeks"] = [1]
        self.assertTrue(self.check(data))

    def test_does_not_mutate_or_repair_input(self):
        data = fixture()
        original = copy.deepcopy(data)
        self.check(data)
        self.assertEqual(original, data)

    def test_cli_rejects_duplicate_keys_nonfinite_json_and_bad_encoding(self):
        self.assertTrue(SCRIPT.exists(), "The standalone timetable validator is missing")
        with tempfile.TemporaryDirectory() as directory:
            path = Path(directory) / "invalid.json"
            for content in [
                b'{"schemaVersion":2,"schemaVersion":1}',
                b'{"credit":NaN}',
                b"{not json}",
                b"\xff",
            ]:
                with self.subTest(content=content):
                    path.write_bytes(content)
                    result = subprocess.run([sys.executable, str(SCRIPT), str(path)], capture_output=True)
                    self.assertEqual(1, result.returncode)
                    self.assertIn(b"INVALID", result.stderr)

    def test_cli_accepts_utf8_bom_and_leaves_input_untouched(self):
        self.assertTrue(SCRIPT.exists(), "The standalone timetable validator is missing")
        with tempfile.TemporaryDirectory() as directory:
            path = Path(directory) / "valid.json"
            content = ("\ufeff" + json.dumps(fixture(), ensure_ascii=False)).encode("utf-8")
            path.write_bytes(content)
            result = subprocess.run([sys.executable, str(SCRIPT), str(path)], capture_output=True)
            self.assertEqual(0, result.returncode, result.stderr)
            self.assertIn(b"VALID", result.stdout)
            self.assertEqual(content, path.read_bytes())


if __name__ == "__main__":
    unittest.main()
