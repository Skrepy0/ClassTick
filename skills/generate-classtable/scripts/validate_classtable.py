"""Read-only validator for the skill's canonical ClassTick schema-v2 output.

Python 3.9+, standard library only. This checks structure, not truth or provenance.
The generation profile is intentionally stricter than the Android parser: unknown
keys, mixed meeting modes and implicit numeric/string coercion are rejected.
"""

import argparse
from datetime import date
import json
from pathlib import Path
import re
import sys


def validate(data):
    """Return field-path errors without changing the supplied JSON value."""
    errors = []

    def object_at(value, path, required, optional=()):
        if not isinstance(value, dict):
            errors.append(f"{path}: must be an object")
            return False
        for key in required:
            if key not in value:
                errors.append(f"{path}.{key}: required")
        for key in value.keys() - set(required) - set(optional):
            errors.append(f"{path}.{key}: unknown field in the generation profile")
        return True

    def text(value, path, maximum=None, nullable=False):
        if value is None and nullable:
            return
        if not isinstance(value, str):
            errors.append(f"{path}: must be a string" + (" or null" if nullable else ""))
            return
        if not nullable and not value.strip():
            errors.append(f"{path}: must not be blank")
        if maximum is not None and len(value.strip().encode("utf-16-le", errors="surrogatepass")) // 2 > maximum:
            errors.append(f"{path}: exceeds {maximum} UTF-16 code units")

    def integer(value, path, minimum, maximum):
        if type(value) is not int or not minimum <= value <= maximum:
            errors.append(f"{path}: must be an integer between {minimum} and {maximum}")
            return False
        return True

    def array(value, path, nonempty=False):
        if not isinstance(value, list) or (nonempty and not value):
            errors.append(f"{path}: must be a " + ("non-empty " if nonempty else "") + "array")
            return False
        return True

    def clock_range(value, path):
        start, end = value.get("startTime"), value.get("endTime")
        clock = r"(?:[01][0-9]|2[0-3]):[0-5][0-9]"
        if not all(isinstance(t, str) and re.fullmatch(clock, t) for t in (start, end)):
            errors.append(f"{path}: startTime/endTime must use 24-hour HH:mm")
        elif end <= start:
            errors.append(f"{path}: endTime must be after startTime on the same day")

    if not object_at(data, "$", ("schemaVersion", "timetable")):
        return errors
    if type(data.get("schemaVersion")) is not int or data.get("schemaVersion") != 2:
        errors.append("$.schemaVersion: generated bundles must use 2")
    table = data.get("timetable")
    path = "$.timetable"
    if not object_at(
        table, path, ("name", "startDate", "totalWeeks", "preset", "courses"),
        ("description", "weekStartDay", "accentColor", "iconKey"),
    ):
        return errors
    text(table.get("name"), path + ".name", 80)
    for key in ("description", "accentColor", "iconKey"):
        if key in table:
            text(table[key], path + "." + key, nullable=True)
    start = table.get("startDate")
    try:
        if not isinstance(start, str) or not re.fullmatch(r"[0-9]{4}-[0-9]{2}-[0-9]{2}", start):
            raise ValueError()
        if date.fromisoformat(start).weekday() != 0:
            errors.append(path + ".startDate: must be a Monday")
    except ValueError:
        errors.append(path + ".startDate: must be a real date in YYYY-MM-DD format")
    total = table.get("totalWeeks")
    total_valid = integer(total, path + ".totalWeeks", 1, 52)
    if table.get("weekStartDay") is not None:
        integer(table["weekStartDay"], path + ".weekStartDay", 1, 7)

    preset = table.get("preset")
    preset_path = path + ".preset"
    period_count = 0
    if object_at(preset, preset_path, ("name", "totalWeeks", "periods")):
        text(preset.get("name"), preset_path + ".name", 120)
        integer(preset.get("totalWeeks"), preset_path + ".totalWeeks", 1, 52)
        if preset.get("totalWeeks") != total:
            errors.append(preset_path + ".totalWeeks: must match timetable.totalWeeks")
        periods = preset.get("periods")
        if array(periods, preset_path + ".periods", nonempty=True):
            period_count = len(periods)
            for index, period in enumerate(periods):
                pp = f"{preset_path}.periods[{index}]"
                if object_at(period, pp, ("number", "startTime", "endTime"), ("label",)):
                    integer(period.get("number"), pp + ".number", index + 1, index + 1)
                    clock_range(period, pp)
                    if "label" in period:
                        text(period["label"], pp + ".label", nullable=True)

    courses = table.get("courses")
    if not array(courses, path + ".courses"):
        return errors
    for index, course in enumerate(courses):
        cp = f"{path}.courses[{index}]"
        optional = ("credit", "category", "defaultTeacher", "defaultLocation", "remarks")
        if not object_at(course, cp, ("name", "color", "meetings"), optional):
            continue
        text(course.get("name"), cp + ".name", 120)
        color = course.get("color")
        if not isinstance(color, str) or not re.fullmatch(r"#[0-9A-Fa-f]{6}", color):
            errors.append(cp + ".color: must be #RRGGBB")
        credit = course.get("credit")
        if credit is not None and (
            type(credit) not in (int, float)
            or not 0 <= credit <= sys.float_info.max
        ):
            errors.append(cp + ".credit: must be a finite non-negative number or null")
        for key in optional[1:]:
            if key in course:
                text(course[key], cp + "." + key, nullable=True)
        meetings = course.get("meetings")
        if not array(meetings, cp + ".meetings", nonempty=True):
            continue
        for mi, meeting in enumerate(meetings):
            mp = f"{cp}.meetings[{mi}]"
            if not object_at(
                meeting, mp, ("dayOfWeek", "mode", "weeks"),
                ("startPeriod", "endPeriod", "startTime", "endTime", "teacher", "location", "remarks"),
            ):
                continue
            integer(meeting.get("dayOfWeek"), mp + ".dayOfWeek", 1, 7)
            mode = meeting.get("mode")
            if mode == "PERIODS":
                first, last = meeting.get("startPeriod"), meeting.get("endPeriod")
                first_valid = integer(first, mp + ".startPeriod", 1, period_count)
                last_valid = integer(last, mp + ".endPeriod", 1, period_count)
                if first_valid and last_valid and last < first:
                    errors.append(mp + ": endPeriod must be >= startPeriod")
                if meeting.get("startTime") is not None or meeting.get("endTime") is not None:
                    errors.append(mp + ": PERIODS must omit/null clock fields")
            elif mode == "CLOCK_RANGE":
                clock_range(meeting, mp)
                if meeting.get("startPeriod") is not None or meeting.get("endPeriod") is not None:
                    errors.append(mp + ": CLOCK_RANGE must omit/null period fields")
            else:
                errors.append(mp + ".mode: must be PERIODS or CLOCK_RANGE")
            weeks = meeting.get("weeks")
            if array(weeks, mp + ".weeks", nonempty=True):
                seen = set()
                for wi, week in enumerate(weeks):
                    if integer(week, f"{mp}.weeks[{wi}]", 1, total if total_valid else 52):
                        if week in seen:
                            errors.append(mp + ".weeks: duplicate week")
                        seen.add(week)
            for key in ("teacher", "location", "remarks"):
                if key in meeting:
                    text(meeting[key], mp + "." + key, nullable=True)
    return errors


def unique_object(pairs):
    result = {}
    for key, value in pairs:
        if key in result:
            raise ValueError(f"duplicate JSON key: {key}")
        result[key] = value
    return result


def reject_constant(value):
    raise ValueError(f"non-finite JSON number: {value}")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("file", type=Path, help="Existing ClassTick timetable JSON (read only)")
    args = parser.parse_args()
    try:
        data = json.loads(
            args.file.read_text(encoding="utf-8-sig"),
            object_pairs_hook=unique_object,
            parse_constant=reject_constant,
        )
        errors = validate(data)
    except (OSError, ValueError, UnicodeError) as error:
        errors = [str(error)]
    if errors:
        print("INVALID\n" + "\n".join(errors), file=sys.stderr)
        return 1
    print("VALID: canonical ClassTick schema v2; factual accuracy still requires source review.")
    return 0


if __name__ == "__main__":
    sys.exit(main())
