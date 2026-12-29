package com.skrepy.classtick.data.settings;

import com.skrepy.classtick.data.local.CourseEntity;
import com.skrepy.classtick.data.local.CourseMeetingEntity;
import com.skrepy.classtick.data.local.PeriodEntity;
import com.skrepy.classtick.data.local.ScheduleDao;
import com.skrepy.classtick.data.local.TimetableEntity;
import com.skrepy.classtick.data.local.TimetablePresetEntity;
import com.skrepy.classtick.data.local.TimetablePresetPeriodEntity;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** Parses, validates and imports the versioned course timetable JSON contract. */
public final class TimetableJsonImportRepository {
  public static final int LEGACY_SCHEMA_VERSION = 1;
  public static final int SUPPORTED_SCHEMA_VERSION = 2;
  private static final int MIN_WEEKS = 1;
  private static final int MAX_WEEKS = 52;
  private static final int MAX_NAME_LENGTH = 120;
  private static final Object IMPORT_LOCK = new Object();

  private final ScheduleDao dao;

  public TimetableJsonImportRepository(ScheduleDao dao) {
    this.dao = dao;
  }

  public ImportPreview parse(String json) {
    if (json == null || json.trim().isEmpty()) {
      throw new ImportException("JSON file is empty");
    }
    try {
      JSONObject root = new JSONObject(json);
      Object rawVersion = root.opt("schemaVersion");
      if (rawVersion == null || rawVersion == JSONObject.NULL) {
        ImportPreview legacyBundle = tryParseVuePressBundle(root);
        if (legacyBundle != null) return legacyBundle;
      }
      int version = requiredInt(root, "schemaVersion", "schemaVersion");
      if (version != LEGACY_SCHEMA_VERSION && version != SUPPORTED_SCHEMA_VERSION) {
        throw new ImportException("Unsupported JSON schema version: " + version);
      }
      JSONObject timetable = requiredObject(root, "timetable", "timetable");
      String name = requiredString(timetable, "name", "timetable.name");
      validateName(name, "timetable.name", 80);
      String description = optionalString(timetable, "description");
      String startDate = requiredString(timetable, "startDate", "timetable.startDate");
      validateMonday(startDate, "timetable.startDate");
      int totalWeeks = requiredInt(timetable, "totalWeeks", "timetable.totalWeeks");
      validateWeeks(totalWeeks, "timetable.totalWeeks");
      if (version == LEGACY_SCHEMA_VERSION) {
        List<PeriodDraft> periods = parsePeriods(timetable, "timetable.periods");
        List<CourseDraft> courses = parseCourses(timetable, periods.size(), totalWeeks);
        return new ImportPreview(
            version,
            name.trim(),
            description,
            startDate,
            totalWeeks,
            1,
            null,
            null,
            null,
            null,
            periods,
            courses);
      }
      JSONObject preset = requiredObject(timetable, "preset", "timetable.preset");
      String presetName = requiredString(preset, "name", "timetable.preset.name");
      validateName(presetName, "timetable.preset.name", MAX_NAME_LENGTH);
      int presetTotalWeeks = requiredInt(preset, "totalWeeks", "timetable.preset.totalWeeks");
      validateWeeks(presetTotalWeeks, "timetable.preset.totalWeeks");
      if (presetTotalWeeks != totalWeeks) {
        throw new ImportException("timetable.preset.totalWeeks must match timetable.totalWeeks");
      }
      List<PeriodDraft> periods = parsePeriods(preset, "timetable.preset.periods");
      int weekStartDay = optionalInt(timetable, "weekStartDay", "timetable.weekStartDay", 1);
      if (weekStartDay < 1 || weekStartDay > 7) {
        throw new ImportException("timetable.weekStartDay must be between 1 and 7");
      }
      List<CourseDraft> courses = parseCourses(timetable, periods.size(), totalWeeks);
      return new ImportPreview(
          version,
          name.trim(),
          description,
          startDate,
          totalWeeks,
          weekStartDay,
          optionalString(timetable, "accentColor"),
          optionalString(timetable, "iconKey"),
          presetName.trim(),
          presetTotalWeeks,
          periods,
          courses);
    } catch (ImportException error) {
      throw error;
    } catch (JSONException | ClassCastException error) {
      throw new ImportException("Invalid JSON format", error);
    }
  }

  /**
   * Accepts the combined schedule-config/schedule-data shape used by the VuePress reference
   * project. It is normalized to the schema-v1 preview so the existing preset-selection and
   * transactional import path remains unchanged.
   */
  private static ImportPreview tryParseVuePressBundle(JSONObject root) throws JSONException {
    JSONObject config = firstObject(root, "config", "scheduleConfig");
    if (config == null && root.opt("schedules") instanceof JSONArray) config = root;
    JSONArray courses = firstArray(root, "courses", "scheduleData", "data");
    if (courses == null && root.opt("scheduleData") instanceof JSONObject) {
      courses = ((JSONObject) root.opt("scheduleData")).optJSONArray("courses");
    }
    if (config == null || courses == null) return null;

    String startDate = firstString(config, "firstWeekBeginTime", "startDate", "firstWeekStartDate");
    if (startDate == null) throw new ImportException("config.firstWeekBeginTime is required");
    validateMonday(startDate, "config.firstWeekBeginTime");
    int totalWeeks = firstInt(config, "totalWeek", "totalWeeks");
    validateWeeks(totalWeeks, "config.totalWeek");

    JSONArray schedules = config.optJSONArray("schedules");
    if (schedules == null || schedules.length() == 0) {
      throw new ImportException("config.schedules must be a non-empty array");
    }
    List<PeriodDraft> periods = new ArrayList<>(schedules.length());
    for (int index = 0; index < schedules.length(); index++) {
      JSONObject schedule = objectAt(schedules, index, "config.schedules[" + index + "]");
      int number = optionalInt(schedule, "id", "config.schedules[" + index + "].id", index + 1);
      if (number != index + 1) {
        throw new ImportException("config.schedules must be numbered continuously from 1");
      }
      String time = requiredString(schedule, "time", "config.schedules[" + index + "].time");
      String[] range = time.trim().split("\\s*-\\s*", -1);
      if (range.length != 2) {
        throw new ImportException("config.schedules[" + index + "].time must use HH:mm-HH:mm");
      }
      validateClockRange(range[0], range[1], "config.schedules[" + index + "].time");
      periods.add(new PeriodDraft(number, optionalString(schedule, "label"), range[0], range[1]));
    }

    List<CourseDraft> parsedCourses = new ArrayList<>(courses.length());
    for (int index = 0; index < courses.length(); index++) {
      parsedCourses.add(
          parseVuePressCourse(
              objectAt(courses, index, "scheduleData[" + index + "]"),
              periods.size(),
              totalWeeks,
              index));
    }
    String name = firstString(root, "name", "timetableName", "title", "scheduleName");
    if (name == null) name = firstString(config, "name", "title", "scheduleName");
    if (name == null) name = "导入课表";
    validateName(name, "timetable.name", 80);
    return new ImportPreview(
        LEGACY_SCHEMA_VERSION,
        name.trim(),
        firstString(root, "description", "remarks"),
        startDate,
        totalWeeks,
        1,
        null,
        null,
        null,
        null,
        periods,
        parsedCourses);
  }

  private static CourseDraft parseVuePressCourse(
      JSONObject course, int periodCount, int totalWeeks, int index) throws JSONException {
    String path = "scheduleData[" + index + "]";
    String name = firstString(course, "name", "courseName");
    if (name == null) throw new ImportException(path + ".name is required");
    validateName(name, path + ".name", MAX_NAME_LENGTH);
    String color = firstString(course, "color", "displayColor");
    if (color == null || !color.matches("#[0-9A-Fa-f]{6}")) {
      throw new ImportException(path + ".displayColor must be a six-digit hex color");
    }
    Double credit = optionalDouble(course, "credit", path + ".credit");
    String category = firstString(course, "category", "type");
    String teacher = firstString(course, "defaultTeacher", "teacher");
    JSONArray teachers = course.optJSONArray("teachers");
    if (teacher == null && teachers != null && teachers.length() > 0) {
      teacher = teachers.optString(0, null);
    }
    String location = firstString(course, "defaultLocation", "location");
    JSONArray dayTimes = firstArray(course, "meetings", "dayTime");
    if (dayTimes == null || dayTimes.length() == 0) {
      throw new ImportException(path + ".dayTime must be a non-empty array");
    }
    JSONArray weekArray = firstArray(course, "weeks", "weekTime");
    if (weekArray == null || weekArray.length() == 0) {
      throw new ImportException(path + ".weekTime must be a non-empty array");
    }
    List<Integer> weeks = new ArrayList<>(weekArray.length());
    Set<Integer> uniqueWeeks = new HashSet<>();
    for (int weekIndex = 0; weekIndex < weekArray.length(); weekIndex++) {
      Object raw = weekArray.get(weekIndex);
      if (!(raw instanceof Number)) {
        throw new ImportException(path + ".weekTime[" + weekIndex + "] must be an integer");
      }
      double numericWeek = ((Number) raw).doubleValue();
      int week = ((Number) raw).intValue();
      if (!Double.isFinite(numericWeek)
          || numericWeek != Math.rint(numericWeek)
          || week < 1
          || week > totalWeeks
          || !uniqueWeeks.add(week)) {
        throw new ImportException(path + ".weekTime contains an invalid or duplicate week");
      }
      weeks.add(week);
    }
    List<MeetingDraft> meetings = new ArrayList<>(dayTimes.length());
    for (int meetingIndex = 0; meetingIndex < dayTimes.length(); meetingIndex++) {
      JSONObject dayTime =
          objectAt(dayTimes, meetingIndex, path + ".dayTime[" + meetingIndex + "]");
      int day = firstInt(dayTime, "dayOfWeek", "day");
      if (day < 1 || day > 7) {
        throw new ImportException(
            path + ".dayTime[" + meetingIndex + "].day must be between 1 and 7");
      }
      Object rawTime = dayTime.opt("time");
      if (rawTime instanceof JSONArray) {
        BitSet periods =
            vuePressPeriods(
                (JSONArray) rawTime, periodCount, path + ".dayTime[" + meetingIndex + "].time");
        // One meeting per contiguous block, without filling gaps in the source list.
        int start = periods.nextSetBit(1);
        while (start >= 0) {
          int after = periods.nextClearBit(start);
          meetings.add(
              new MeetingDraft(
                  day,
                  CourseMeetingEntity.MODE_PERIODS,
                  start,
                  after - 1,
                  null,
                  null,
                  weeks,
                  firstString(dayTime, "teacher"),
                  firstString(dayTime, "location"),
                  firstString(dayTime, "remarks")));
          start = periods.nextSetBit(after);
        }
      } else if (rawTime instanceof JSONObject) {
        JSONObject clockRange = (JSONObject) rawTime;
        String start = firstString(clockRange, "classBeginTime", "startTime");
        String end = firstString(clockRange, "classEndTime", "endTime");
        if (start == null || end == null) {
          throw new ImportException(path + ".dayTime[" + meetingIndex + "].time is invalid");
        }
        validateClockRange(start, end, path + ".dayTime[" + meetingIndex + "].time");
        meetings.add(
            new MeetingDraft(
                day,
                CourseMeetingEntity.MODE_CLOCK_RANGE,
                null,
                null,
                start,
                end,
                weeks,
                firstString(dayTime, "teacher"),
                firstString(dayTime, "location"),
                firstString(dayTime, "remarks")));
      } else {
        throw new ImportException(path + ".dayTime[" + meetingIndex + "].time is invalid");
      }
    }
    return new CourseDraft(
        name.trim(),
        color,
        credit,
        category,
        teacher,
        location,
        firstString(course, "remarks"),
        meetings);
  }

  private static BitSet vuePressPeriods(JSONArray values, int periodCount, String path)
      throws JSONException {
    if (values.length() == 0) throw new ImportException(path + " must not be empty");
    BitSet periods = new BitSet();
    if (values.length() == 2) {
      // Preserve the existing inclusive [start, end] format, including [n, n].
      int start = integerAt(values, 0, path + "[0]");
      int end = integerAt(values, 1, path + "[1]");
      if (start < 1 || end < start || end > periodCount) {
        throw new ImportException(path + " has an invalid period range");
      }
      periods.set(start, end + 1);
    } else {
      for (int i = 0; i < values.length(); i++) {
        int period = integerAt(values, i, path + "[" + i + "]");
        if (period < 1 || period > periodCount) {
          throw new ImportException(path + "[" + i + "] is outside the schedule");
        }
        periods.set(period);
      }
    }
    return periods;
  }

  private static JSONObject firstObject(JSONObject object, String... keys) {
    for (String key : keys) {
      Object value = object.opt(key);
      if (value instanceof JSONObject) return (JSONObject) value;
    }
    return null;
  }

  private static JSONArray firstArray(JSONObject object, String... keys) {
    for (String key : keys) {
      Object value = object.opt(key);
      if (value instanceof JSONArray) return (JSONArray) value;
    }
    return null;
  }

  private static String firstString(JSONObject object, String... keys) {
    for (String key : keys) {
      String value = optionalString(object, key);
      if (value != null) return value;
    }
    return null;
  }

  private static int firstInt(JSONObject object, String... keys) {
    for (String key : keys) {
      Object value = object.opt(key);
      if (value != null && value != JSONObject.NULL) {
        if (!(value instanceof Number)
            || ((Number) value).doubleValue() != ((Number) value).intValue()) {
          throw new ImportException(key + " must be an integer");
        }
        return ((Number) value).intValue();
      }
    }
    throw new ImportException(keys[0] + " is required");
  }

  private static int integerAt(JSONArray array, int index, String path) throws JSONException {
    Object value = array.get(index);
    if (!(value instanceof Number)
        || ((Number) value).doubleValue() != ((Number) value).intValue()) {
      throw new ImportException(path + " must be an integer");
    }
    return ((Number) value).intValue();
  }

  public long importJson(String json) {
    if (dao == null) throw new ImportException("Timetable store unavailable");
    ImportPreview preview = parse(json);
    if (preview.schemaVersion != SUPPORTED_SCHEMA_VERSION) {
      throw new ImportException("Schema v1 imports require a selected timetable preset");
    }
    return importV2(preview);
  }

  public long importJson(String json, long presetId) {
    if (dao == null) throw new ImportException("Timetable store unavailable");
    ImportPreview preview = parse(json);
    if (preview.schemaVersion == SUPPORTED_SCHEMA_VERSION) return importV2(preview);
    TimetablePresetEntity preset = dao.findPresetById(presetId);
    if (preset == null) throw new ImportException("Selected timetable preset is unavailable");
    if (preset.totalWeeks != preview.totalWeeks) {
      throw new ImportException(
          "The selected timetable preset must have " + preview.totalWeeks + " teaching weeks");
    }
    List<TimetablePresetPeriodEntity> presetPeriods = dao.findPresetPeriods(presetId);
    if (presetPeriods.size() != preview.periods.size()) {
      throw new ImportException("The selected timetable preset has a different number of periods");
    }

    long now = System.currentTimeMillis();
    ensureTimetableNameAvailable(preview.name);
    TimetableEntity timetable =
        new TimetableEntity(
            0L,
            preset.id,
            preview.name,
            preview.description,
            preview.startDate,
            preset.totalWeeks,
            1,
            null,
            null,
            false,
            null,
            null,
            now,
            now);
    List<CourseEntity> courses = new ArrayList<>();
    List<PeriodEntity> periods = new ArrayList<>();
    Map<Integer, PeriodDraft> labelsByNumber = new HashMap<>();
    for (PeriodDraft period : preview.periods) {
      labelsByNumber.put(period.number, period);
    }
    for (TimetablePresetPeriodEntity presetPeriod : presetPeriods) {
      PeriodDraft importedPeriod = labelsByNumber.get(presetPeriod.number);
      periods.add(
          new PeriodEntity(
              0L,
              0L,
              presetPeriod.number,
              importedPeriod == null ? null : importedPeriod.label,
              presetPeriod.startTime,
              presetPeriod.endTime,
              null,
              true));
    }
    List<List<CourseMeetingEntity>> meetings = new ArrayList<>();
    List<List<List<Integer>>> weeks = new ArrayList<>();
    for (CourseDraft draft : preview.courses) {
      courses.add(
          new CourseEntity(
              0L,
              0L,
              draft.name,
              draft.color,
              draft.credit,
              draft.category,
              draft.defaultTeacher,
              draft.defaultLocation,
              draft.remarks,
              now,
              now,
              false));
      List<CourseMeetingEntity> courseMeetings = new ArrayList<>();
      List<List<Integer>> courseWeeks = new ArrayList<>();
      for (MeetingDraft meeting : draft.meetings) {
        courseMeetings.add(
            new CourseMeetingEntity(
                0L,
                0L,
                meeting.dayOfWeek,
                meeting.mode,
                meeting.startPeriod,
                meeting.endPeriod,
                meeting.startTime,
                meeting.endTime,
                meeting.teacher,
                meeting.location,
                meeting.remarks));
        courseWeeks.add(new ArrayList<>(meeting.weeks));
      }
      meetings.add(courseMeetings);
      weeks.add(courseWeeks);
    }
    return dao.importTimetable(timetable, periods, courses, meetings, weeks);
  }

  private long importV2(ImportPreview preview) {
    synchronized (IMPORT_LOCK) {
      return importV2Locked(preview);
    }
  }

  private long importV2Locked(ImportPreview preview) {
    long now = System.currentTimeMillis();
    Set<String> presetNames = new HashSet<>();
    for (TimetablePresetEntity existing : dao.findAllPresets()) {
      if (existing != null && existing.name != null) presetNames.add(existing.name);
    }
    Set<String> timetableNames = new HashSet<>();
    for (TimetableEntity existing : dao.findAllTimetablesForImport()) {
      if (existing != null && existing.name != null) timetableNames.add(existing.name);
    }
    String presetName = uniqueName(preview.presetName, presetNames);
    String timetableName = uniqueName(preview.name, timetableNames);
    TimetablePresetEntity preset =
        new TimetablePresetEntity(0L, presetName, preview.presetTotalWeeks, false, now, now);
    List<TimetablePresetPeriodEntity> presetPeriods = new ArrayList<>();
    for (PeriodDraft period : preview.periods) {
      presetPeriods.add(
          new TimetablePresetPeriodEntity(0L, 0L, period.number, period.startTime, period.endTime));
    }
    TimetableEntity timetable =
        new TimetableEntity(
            0L,
            0L,
            timetableName,
            preview.description,
            preview.startDate,
            preview.totalWeeks,
            preview.weekStartDay,
            preview.accentColor,
            preview.iconKey,
            false,
            null,
            null,
            now,
            now);
    List<PeriodEntity> periods = new ArrayList<>();
    for (PeriodDraft period : preview.periods) {
      periods.add(
          new PeriodEntity(
              0L, 0L, period.number, period.label, period.startTime, period.endTime, null, true));
    }
    List<CourseEntity> courses = new ArrayList<>();
    List<List<CourseMeetingEntity>> meetings = new ArrayList<>();
    List<List<List<Integer>>> weeks = new ArrayList<>();
    appendCourses(preview, now, courses, meetings, weeks);
    return dao.importTimetableBundle(
        preset, presetPeriods, timetable, periods, courses, meetings, weeks);
  }

  public static String uniqueName(String name, Set<String> existingNames) {
    if (name == null || name.trim().isEmpty()) throw new ImportException("Name is required");
    String base = name.trim();
    Set<String> occupied = new HashSet<>();
    String matchingName = null;
    if (existingNames != null) {
      for (String existing : existingNames) {
        if (existing != null) {
          String trimmed = existing.trim();
          occupied.add(trimmed.toLowerCase(Locale.ROOT));
          if (matchingName == null && trimmed.equalsIgnoreCase(base)) matchingName = trimmed;
        }
      }
    }
    if (matchingName == null) return base;
    base = matchingName;
    for (int suffix = 2; ; suffix++) {
      String candidate = base + " (" + suffix + ")";
      if (!occupied.contains(candidate.toLowerCase(Locale.ROOT))) return candidate;
    }
  }

  private static void appendCourses(
      ImportPreview preview,
      long now,
      List<CourseEntity> courses,
      List<List<CourseMeetingEntity>> meetings,
      List<List<List<Integer>>> weeks) {
    for (CourseDraft draft : preview.courses) {
      courses.add(
          new CourseEntity(
              0L,
              0L,
              draft.name,
              draft.color,
              draft.credit,
              draft.category,
              draft.defaultTeacher,
              draft.defaultLocation,
              draft.remarks,
              now,
              now,
              false));
      List<CourseMeetingEntity> courseMeetings = new ArrayList<>();
      List<List<Integer>> courseWeeks = new ArrayList<>();
      for (MeetingDraft meeting : draft.meetings) {
        courseMeetings.add(
            new CourseMeetingEntity(
                0L,
                0L,
                meeting.dayOfWeek,
                meeting.mode,
                meeting.startPeriod,
                meeting.endPeriod,
                meeting.startTime,
                meeting.endTime,
                meeting.teacher,
                meeting.location,
                meeting.remarks));
        courseWeeks.add(new ArrayList<>(meeting.weeks));
      }
      meetings.add(courseMeetings);
      weeks.add(courseWeeks);
    }
  }

  private void ensureTimetableNameAvailable(String name) {
    for (TimetableEntity existing : dao.findAllTimetables()) {
      if (existing.name != null && existing.name.equalsIgnoreCase(name)) {
        throw new ImportException("Timetable name already exists");
      }
    }
  }

  private static List<PeriodDraft> parsePeriods(JSONObject timetable, String path)
      throws JSONException {
    JSONArray array = requiredArray(timetable, "periods", path);
    if (array.length() == 0) throw new ImportException(path + " must not be empty");
    List<PeriodDraft> periods = new ArrayList<>(array.length());
    for (int index = 0; index < array.length(); index++) {
      String periodPath = path + "[" + index + "]";
      JSONObject period = objectAt(array, index, periodPath);
      int number = requiredInt(period, "number", periodPath + ".number");
      if (number != index + 1) {
        throw new ImportException("Periods must be numbered continuously from 1");
      }
      String start = requiredString(period, "startTime", periodPath + ".startTime");
      String end = requiredString(period, "endTime", periodPath + ".endTime");
      validateClockRange(start, end, periodPath);
      periods.add(new PeriodDraft(number, optionalString(period, "label"), start, end));
    }
    return periods;
  }

  private static List<CourseDraft> parseCourses(
      JSONObject timetable, int periodCount, int totalWeeks) throws JSONException {
    JSONArray array = requiredArray(timetable, "courses", "timetable.courses");
    List<CourseDraft> courses = new ArrayList<>(array.length());
    for (int index = 0; index < array.length(); index++) {
      String path = "timetable.courses[" + index + "]";
      JSONObject course = objectAt(array, index, path);
      String name = requiredString(course, "name", path + ".name");
      validateName(name, path + ".name", MAX_NAME_LENGTH);
      String color = requiredString(course, "color", path + ".color");
      if (!color.matches("#[0-9A-Fa-f]{6}")) {
        throw new ImportException(path + ".color must be a six-digit hex color");
      }
      Double credit = optionalDouble(course, "credit", path + ".credit");
      if (credit != null && (credit.isNaN() || credit.isInfinite() || credit < 0)) {
        throw new ImportException(path + ".credit must be a non-negative number");
      }
      JSONArray meetingArray = requiredArray(course, "meetings", path + ".meetings");
      if (meetingArray.length() == 0) {
        throw new ImportException(path + ".meetings must not be empty");
      }
      List<MeetingDraft> meetings = new ArrayList<>(meetingArray.length());
      for (int meetingIndex = 0; meetingIndex < meetingArray.length(); meetingIndex++) {
        String meetingPath = path + ".meetings[" + meetingIndex + "]";
        JSONObject meeting = objectAt(meetingArray, meetingIndex, meetingPath);
        int day = requiredInt(meeting, "dayOfWeek", meetingPath + ".dayOfWeek");
        if (day < 1 || day > 7) {
          throw new ImportException(meetingPath + ".dayOfWeek must be between 1 and 7");
        }
        String mode =
            requiredString(meeting, "mode", meetingPath + ".mode").toUpperCase(Locale.ROOT);
        Integer startPeriod = null;
        Integer endPeriod = null;
        String startTime = null;
        String endTime = null;
        if (CourseMeetingEntity.MODE_PERIODS.equals(mode)) {
          startPeriod = requiredInt(meeting, "startPeriod", meetingPath + ".startPeriod");
          endPeriod = requiredInt(meeting, "endPeriod", meetingPath + ".endPeriod");
          if (startPeriod < 1 || endPeriod < startPeriod || endPeriod > periodCount) {
            throw new ImportException(meetingPath + " has an invalid period range");
          }
        } else if (CourseMeetingEntity.MODE_CLOCK_RANGE.equals(mode)) {
          startTime = requiredString(meeting, "startTime", meetingPath + ".startTime");
          endTime = requiredString(meeting, "endTime", meetingPath + ".endTime");
          validateClockRange(startTime, endTime, meetingPath);
        } else {
          throw new ImportException(meetingPath + ".mode must be PERIODS or CLOCK_RANGE");
        }
        JSONArray weekArray = requiredArray(meeting, "weeks", meetingPath + ".weeks");
        if (weekArray.length() == 0) {
          throw new ImportException(meetingPath + ".weeks must not be empty");
        }
        Set<Integer> uniqueWeeks = new HashSet<>();
        List<Integer> weeks = new ArrayList<>(weekArray.length());
        for (int weekIndex = 0; weekIndex < weekArray.length(); weekIndex++) {
          Object raw = weekArray.get(weekIndex);
          if (!(raw instanceof Number)) {
            throw new ImportException(meetingPath + ".weeks[" + weekIndex + "] must be an integer");
          }
          double numericWeek = ((Number) raw).doubleValue();
          if (!Double.isFinite(numericWeek)
              || numericWeek != Math.rint(numericWeek)
              || numericWeek < 1
              || numericWeek > totalWeeks) {
            throw new ImportException(meetingPath + ".weeks[" + weekIndex + "] must be an integer");
          }
          int week = ((Number) raw).intValue();
          if (!uniqueWeeks.add(week)) {
            throw new ImportException(meetingPath + ".weeks contains an invalid or duplicate week");
          }
          weeks.add(week);
        }
        meetings.add(
            new MeetingDraft(
                day,
                mode,
                startPeriod,
                endPeriod,
                startTime,
                endTime,
                weeks,
                optionalString(meeting, "teacher"),
                optionalString(meeting, "location"),
                optionalString(meeting, "remarks")));
      }
      courses.add(
          new CourseDraft(
              name.trim(),
              color,
              credit,
              optionalString(course, "category"),
              optionalString(course, "defaultTeacher"),
              optionalString(course, "defaultLocation"),
              optionalString(course, "remarks"),
              meetings));
    }
    return courses;
  }

  private static void validateName(String value, String path, int maxLength) {
    if (value == null || value.trim().isEmpty() || value.trim().length() > maxLength) {
      throw new ImportException(path + " must contain 1-" + maxLength + " characters");
    }
  }

  private static void validateWeeks(int weeks, String path) {
    if (weeks < MIN_WEEKS || weeks > MAX_WEEKS) {
      throw new ImportException(path + " must be between " + MIN_WEEKS + " and " + MAX_WEEKS);
    }
  }

  private static void validateMonday(String value, String path) {
    try {
      if (!LocalDate.parse(value).getDayOfWeek().equals(java.time.DayOfWeek.MONDAY)) {
        throw new ImportException(path + " must be a Monday");
      }
    } catch (DateTimeParseException error) {
      throw new ImportException(path + " must use yyyy-MM-dd", error);
    }
  }

  private static void validateClockRange(String start, String end, String path) {
    int startMinutes = clockMinutes(start);
    int endMinutes = clockMinutes(end);
    if (startMinutes < 0 || endMinutes < 0 || endMinutes <= startMinutes) {
      throw new ImportException(path + " must contain a valid non-midnight time range");
    }
  }

  private static int clockMinutes(String value) {
    if (value == null || !value.matches("(?:[01]\\d|2[0-3]):[0-5]\\d")) return -1;
    return Integer.parseInt(value.substring(0, 2)) * 60 + Integer.parseInt(value.substring(3, 5));
  }

  private static JSONObject requiredObject(JSONObject object, String key, String path)
      throws JSONException {
    Object value = object.opt(key);
    if (!(value instanceof JSONObject)) throw new ImportException(path + " must be an object");
    return (JSONObject) value;
  }

  private static JSONArray requiredArray(JSONObject object, String key, String path)
      throws JSONException {
    Object value = object.opt(key);
    if (!(value instanceof JSONArray)) throw new ImportException(path + " must be an array");
    return (JSONArray) value;
  }

  private static JSONObject objectAt(JSONArray array, int index, String path) throws JSONException {
    Object value = array.get(index);
    if (!(value instanceof JSONObject)) throw new ImportException(path + " must be an object");
    return (JSONObject) value;
  }

  private static String requiredString(JSONObject object, String key, String path) {
    Object value = object.opt(key);
    if (!(value instanceof String) || ((String) value).trim().isEmpty()) {
      throw new ImportException(path + " is required");
    }
    return (String) value;
  }

  private static String optionalString(JSONObject object, String key) {
    Object value = object.opt(key);
    return value instanceof String && !((String) value).trim().isEmpty()
        ? ((String) value).trim()
        : null;
  }

  private static int requiredInt(JSONObject object, String key, String path) {
    Object value = object.opt(key);
    if (!(value instanceof Number)
        || ((Number) value).doubleValue() != ((Number) value).intValue()) {
      throw new ImportException(path + " must be an integer");
    }
    return ((Number) value).intValue();
  }

  private static int optionalInt(JSONObject object, String key, String path, int defaultValue) {
    Object value = object.opt(key);
    if (value == null || value == JSONObject.NULL) return defaultValue;
    if (!(value instanceof Number)
        || ((Number) value).doubleValue() != ((Number) value).intValue()) {
      throw new ImportException(path + " must be an integer");
    }
    return ((Number) value).intValue();
  }

  private static Double optionalDouble(JSONObject object, String key, String path) {
    Object value = object.opt(key);
    if (value == null || value == JSONObject.NULL) return null;
    if (!(value instanceof Number)) throw new ImportException(path + " must be a number");
    return ((Number) value).doubleValue();
  }

  public static final class ImportPreview {
    public final int schemaVersion;
    public final String name;
    public final String description;
    public final String startDate;
    public final int totalWeeks;
    public final int weekStartDay;
    public final String accentColor;
    public final String iconKey;
    public final String presetName;
    public final Integer presetTotalWeeks;
    public final List<PeriodDraft> periods;
    public final List<CourseDraft> courses;

    ImportPreview(
        int schemaVersion,
        String name,
        String description,
        String startDate,
        int totalWeeks,
        int weekStartDay,
        String accentColor,
        String iconKey,
        String presetName,
        Integer presetTotalWeeks,
        List<PeriodDraft> periods,
        List<CourseDraft> courses) {
      this.schemaVersion = schemaVersion;
      this.name = name;
      this.description = description;
      this.startDate = startDate;
      this.totalWeeks = totalWeeks;
      this.weekStartDay = weekStartDay;
      this.accentColor = accentColor;
      this.iconKey = iconKey;
      this.presetName = presetName;
      this.presetTotalWeeks = presetTotalWeeks;
      this.periods = Collections.unmodifiableList(new ArrayList<>(periods));
      this.courses = Collections.unmodifiableList(new ArrayList<>(courses));
    }

    public int meetingCount() {
      int count = 0;
      for (CourseDraft course : courses) count += course.meetings.size();
      return count;
    }
  }

  public static final class PeriodDraft {
    public final int number;
    public final String label;
    public final String startTime;
    public final String endTime;

    PeriodDraft(int number, String label, String startTime, String endTime) {
      this.number = number;
      this.label = label;
      this.startTime = startTime;
      this.endTime = endTime;
    }
  }

  public static final class CourseDraft {
    public final String name;
    public final String color;
    public final Double credit;
    public final String category;
    public final String defaultTeacher;
    public final String defaultLocation;
    public final String remarks;
    public final List<MeetingDraft> meetings;

    CourseDraft(
        String name,
        String color,
        Double credit,
        String category,
        String defaultTeacher,
        String defaultLocation,
        String remarks,
        List<MeetingDraft> meetings) {
      this.name = name;
      this.color = color;
      this.credit = credit;
      this.category = category;
      this.defaultTeacher = defaultTeacher;
      this.defaultLocation = defaultLocation;
      this.remarks = remarks;
      this.meetings = java.util.Collections.unmodifiableList(new ArrayList<>(meetings));
    }
  }

  public static final class MeetingDraft {
    public final int dayOfWeek;
    public final String mode;
    public final Integer startPeriod;
    public final Integer endPeriod;
    public final String startTime;
    public final String endTime;
    public final List<Integer> weeks;
    public final String teacher;
    public final String location;
    public final String remarks;

    MeetingDraft(
        int dayOfWeek,
        String mode,
        Integer startPeriod,
        Integer endPeriod,
        String startTime,
        String endTime,
        List<Integer> weeks,
        String teacher,
        String location,
        String remarks) {
      this.dayOfWeek = dayOfWeek;
      this.mode = mode;
      this.startPeriod = startPeriod;
      this.endPeriod = endPeriod;
      this.startTime = startTime;
      this.endTime = endTime;
      this.weeks = java.util.Collections.unmodifiableList(new ArrayList<>(weeks));
      this.teacher = teacher;
      this.location = location;
      this.remarks = remarks;
    }
  }

  public static final class ImportException extends IllegalArgumentException {
    public ImportException(String message) {
      super(message);
    }

    ImportException(String message, Throwable cause) {
      super(message, cause);
    }
  }
}
