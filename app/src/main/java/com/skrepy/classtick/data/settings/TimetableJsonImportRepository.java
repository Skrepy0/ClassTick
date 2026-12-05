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
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** Parses, validates and imports the versioned course timetable JSON contract. */
public final class TimetableJsonImportRepository {
  public static final int SUPPORTED_SCHEMA_VERSION = 1;
  private static final int MIN_WEEKS = 1;
  private static final int MAX_WEEKS = 52;
  private static final int MAX_NAME_LENGTH = 120;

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
      int version = requiredInt(root, "schemaVersion", "schemaVersion");
      if (version != SUPPORTED_SCHEMA_VERSION) {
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
      List<PeriodDraft> periods = parsePeriods(timetable);
      List<CourseDraft> courses = parseCourses(timetable, periods.size(), totalWeeks);
      return new ImportPreview(
          version, name.trim(), description, startDate, totalWeeks, periods, courses);
    } catch (ImportException error) {
      throw error;
    } catch (JSONException | ClassCastException error) {
      throw new ImportException("Invalid JSON format", error);
    }
  }

  public long importJson(String json, long presetId) {
    if (dao == null) throw new ImportException("Timetable store unavailable");
    ImportPreview preview = parse(json);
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
    for (PeriodDraft period : preview.periods) {
      periods.add(
          new PeriodEntity(
              0L, 0L, period.number, period.label, period.startTime, period.endTime, null, true));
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

  private void ensureTimetableNameAvailable(String name) {
    for (TimetableEntity existing : dao.findAllTimetables()) {
      if (existing.name != null && existing.name.equalsIgnoreCase(name)) {
        throw new ImportException("Timetable name already exists");
      }
    }
  }

  private static List<PeriodDraft> parsePeriods(JSONObject timetable) throws JSONException {
    JSONArray array = requiredArray(timetable, "periods", "timetable.periods");
    if (array.length() == 0) throw new ImportException("timetable.periods must not be empty");
    List<PeriodDraft> periods = new ArrayList<>(array.length());
    for (int index = 0; index < array.length(); index++) {
      JSONObject period = objectAt(array, index, "timetable.periods[" + index + "]");
      int number = requiredInt(period, "number", "timetable.periods[" + index + "].number");
      if (number != index + 1) {
        throw new ImportException("Periods must be numbered continuously from 1");
      }
      String start =
          requiredString(period, "startTime", "timetable.periods[" + index + "].startTime");
      String end = requiredString(period, "endTime", "timetable.periods[" + index + "].endTime");
      validateClockRange(start, end, "timetable.periods[" + index + "]");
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
          int week = ((Number) raw).intValue();
          if (week < 1 || week > totalWeeks || !uniqueWeeks.add(week)) {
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
    public final List<PeriodDraft> periods;
    public final List<CourseDraft> courses;

    ImportPreview(
        int schemaVersion,
        String name,
        String description,
        String startDate,
        int totalWeeks,
        List<PeriodDraft> periods,
        List<CourseDraft> courses) {
      this.schemaVersion = schemaVersion;
      this.name = name;
      this.description = description;
      this.startDate = startDate;
      this.totalWeeks = totalWeeks;
      this.periods = java.util.Collections.unmodifiableList(new ArrayList<>(periods));
      this.courses = java.util.Collections.unmodifiableList(new ArrayList<>(courses));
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
