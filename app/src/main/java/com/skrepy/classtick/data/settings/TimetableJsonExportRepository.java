package com.skrepy.classtick.data.settings;

import com.skrepy.classtick.data.local.CourseEntity;
import com.skrepy.classtick.data.local.CourseMeetingEntity;
import com.skrepy.classtick.data.local.MeetingWeekEntity;
import com.skrepy.classtick.data.local.PeriodEntity;
import com.skrepy.classtick.data.local.ScheduleDao;
import com.skrepy.classtick.data.local.TimetableEntity;
import com.skrepy.classtick.data.local.TimetablePresetEntity;
import com.skrepy.classtick.data.local.TimetablePresetPeriodEntity;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/** Reads one timetable and serializes its self-contained schema v2 export bundle. */
public final class TimetableJsonExportRepository {
  public static final int SCHEMA_VERSION = 2;

  private final Reader reader;

  public TimetableJsonExportRepository(ScheduleDao dao) {
    this(dao == null ? null : new DaoReader(dao));
  }

  TimetableJsonExportRepository(Reader reader) {
    this.reader = reader;
  }

  public String exportJson(long timetableId) {
    ExportSnapshot snapshot = loadSnapshot(timetableId);
    StringBuilder json = new StringBuilder();
    json.append('{');
    appendKey(json, "schemaVersion", true);
    json.append(SCHEMA_VERSION);
    appendKey(json, "timetable", false);
    appendTimetable(json, snapshot);
    json.append('}');
    return json.toString();
  }

  private ExportSnapshot loadSnapshot(long timetableId) {
    if (reader == null) throw new ExportException("Timetable store unavailable");
    TimetableEntity timetable = reader.findTimetableById(timetableId);
    if (timetable == null || timetable.deletedAt != null) {
      throw new ExportException("Timetable is unavailable");
    }
    TimetablePresetEntity preset = reader.findPresetById(timetable.presetId);
    if (preset == null) throw new ExportException("Timetable preset is unavailable");
    List<TimetablePresetPeriodEntity> periods = new ArrayList<>();
    List<TimetablePresetPeriodEntity> presetPeriods = reader.findPresetPeriods(preset.id);
    if (presetPeriods != null && !presetPeriods.isEmpty()) {
      periods.addAll(presetPeriods);
    } else {
      List<PeriodEntity> timetablePeriods = reader.findPeriodsForTimetable(timetable.id);
      if (timetablePeriods != null) {
        for (PeriodEntity period : timetablePeriods) {
          if (period == null) {
            throw new ExportException("Timetable contains an invalid period");
          }
          periods.add(
              new TimetablePresetPeriodEntity(
                  0L, preset.id, period.number, period.startTime, period.endTime));
        }
      }
    }
    return ExportSnapshot.from(
        timetable, preset, periods, reader.findCoursesWithMeetingsForTimetable(timetable.id));
  }

  private static void appendTimetable(StringBuilder json, ExportSnapshot snapshot) {
    json.append('{');
    appendKey(json, "name", true);
    appendString(json, snapshot.name);
    appendKey(json, "description", false);
    appendString(json, snapshot.description);
    appendKey(json, "startDate", false);
    appendString(json, snapshot.startDate);
    appendKey(json, "totalWeeks", false);
    json.append(snapshot.totalWeeks);
    appendKey(json, "weekStartDay", false);
    json.append(snapshot.weekStartDay);
    appendKey(json, "accentColor", false);
    appendString(json, snapshot.accentColor);
    appendKey(json, "iconKey", false);
    appendString(json, snapshot.iconKey);
    appendKey(json, "preset", false);
    appendPreset(json, snapshot);
    appendKey(json, "courses", false);
    json.append('[');
    for (int index = 0; index < snapshot.courses.size(); index++) {
      if (index > 0) json.append(',');
      appendCourse(json, snapshot.courses.get(index));
    }
    json.append(']');
    json.append('}');
  }

  private static void appendPreset(StringBuilder json, ExportSnapshot snapshot) {
    json.append('{');
    appendKey(json, "name", true);
    appendString(json, snapshot.presetName);
    appendKey(json, "totalWeeks", false);
    json.append(snapshot.presetTotalWeeks);
    appendKey(json, "periods", false);
    json.append('[');
    for (int index = 0; index < snapshot.periods.size(); index++) {
      if (index > 0) json.append(',');
      PeriodSnapshot period = snapshot.periods.get(index);
      json.append('{');
      appendKey(json, "number", true);
      json.append(period.number);
      appendKey(json, "startTime", false);
      appendString(json, period.startTime);
      appendKey(json, "endTime", false);
      appendString(json, period.endTime);
      json.append('}');
    }
    json.append(']');
    json.append('}');
  }

  private static void appendCourse(StringBuilder json, CourseSnapshot course) {
    json.append('{');
    appendKey(json, "name", true);
    appendString(json, course.name);
    appendKey(json, "color", false);
    appendString(json, course.color);
    appendKey(json, "credit", false);
    appendNumber(json, course.credit);
    appendKey(json, "category", false);
    appendString(json, course.category);
    appendKey(json, "defaultTeacher", false);
    appendString(json, course.defaultTeacher);
    appendKey(json, "defaultLocation", false);
    appendString(json, course.defaultLocation);
    appendKey(json, "remarks", false);
    appendString(json, course.remarks);
    appendKey(json, "meetings", false);
    json.append('[');
    for (int index = 0; index < course.meetings.size(); index++) {
      if (index > 0) json.append(',');
      appendMeeting(json, course.meetings.get(index));
    }
    json.append(']');
    json.append('}');
  }

  private static void appendMeeting(StringBuilder json, MeetingSnapshot meeting) {
    json.append('{');
    appendKey(json, "dayOfWeek", true);
    json.append(meeting.dayOfWeek);
    appendKey(json, "mode", false);
    appendString(json, meeting.mode);
    appendKey(json, "startPeriod", false);
    appendNumber(json, meeting.startPeriod);
    appendKey(json, "endPeriod", false);
    appendNumber(json, meeting.endPeriod);
    appendKey(json, "startTime", false);
    appendString(json, meeting.startTime);
    appendKey(json, "endTime", false);
    appendString(json, meeting.endTime);
    appendKey(json, "teacher", false);
    appendString(json, meeting.teacher);
    appendKey(json, "location", false);
    appendString(json, meeting.location);
    appendKey(json, "remarks", false);
    appendString(json, meeting.remarks);
    appendKey(json, "weeks", false);
    json.append('[');
    for (int index = 0; index < meeting.weeks.size(); index++) {
      if (index > 0) json.append(',');
      json.append(meeting.weeks.get(index));
    }
    json.append(']');
    json.append('}');
  }

  private static void appendKey(StringBuilder json, String key, boolean first) {
    if (!first) json.append(',');
    appendString(json, key);
    json.append(':');
  }

  private static void appendString(StringBuilder json, String value) {
    if (value == null) {
      json.append("null");
      return;
    }
    json.append('"');
    for (int index = 0; index < value.length(); index++) {
      char character = value.charAt(index);
      switch (character) {
        case '\\':
          json.append("\\\\");
          break;
        case '"':
          json.append("\\\"");
          break;
        case '\b':
          json.append("\\b");
          break;
        case '\f':
          json.append("\\f");
          break;
        case '\n':
          json.append("\\n");
          break;
        case '\r':
          json.append("\\r");
          break;
        case '\t':
          json.append("\\t");
          break;
        default:
          if (character < 0x20) {
            json.append(String.format("\\u%04x", (int) character));
          } else {
            json.append(character);
          }
      }
    }
    json.append('"');
  }

  private static void appendNumber(StringBuilder json, Number value) {
    if (value == null) {
      json.append("null");
      return;
    }
    if (value instanceof Double && (!Double.isFinite(value.doubleValue()))) {
      throw new ExportException("Timetable contains an invalid number");
    }
    json.append(value);
  }

  private static <T> List<T> copyAndSort(List<T> values, Comparator<T> comparator) {
    List<T> result = values == null ? new ArrayList<>() : new ArrayList<>(values);
    result.sort(comparator);
    return result;
  }

  public interface Reader {
    TimetableEntity findTimetableById(long timetableId);

    TimetablePresetEntity findPresetById(long presetId);

    List<TimetablePresetPeriodEntity> findPresetPeriods(long presetId);

    default List<PeriodEntity> findPeriodsForTimetable(long timetableId) {
      return Collections.emptyList();
    }

    List<ScheduleDao.CourseWithMeetings> findCoursesWithMeetingsForTimetable(long timetableId);
  }

  private static final class DaoReader implements Reader {
    private final ScheduleDao dao;

    DaoReader(ScheduleDao dao) {
      this.dao = dao;
    }

    @Override
    public TimetableEntity findTimetableById(long timetableId) {
      return dao.findTimetableById(timetableId);
    }

    @Override
    public TimetablePresetEntity findPresetById(long presetId) {
      return dao.findPresetById(presetId);
    }

    @Override
    public List<TimetablePresetPeriodEntity> findPresetPeriods(long presetId) {
      return dao.findPresetPeriods(presetId);
    }

    @Override
    public List<PeriodEntity> findPeriodsForTimetable(long timetableId) {
      return dao.findPeriodsForTimetable(timetableId);
    }

    @Override
    public List<ScheduleDao.CourseWithMeetings> findCoursesWithMeetingsForTimetable(
        long timetableId) {
      return dao.findCoursesWithMeetingsForTimetable(timetableId);
    }
  }

  private static final class ExportSnapshot {
    private final String name;
    private final String description;
    private final String startDate;
    private final int totalWeeks;
    private final int weekStartDay;
    private final String accentColor;
    private final String iconKey;
    private final String presetName;
    private final int presetTotalWeeks;
    private final List<PeriodSnapshot> periods;
    private final List<CourseSnapshot> courses;

    private ExportSnapshot(
        TimetableEntity timetable,
        TimetablePresetEntity preset,
        List<TimetablePresetPeriodEntity> periods,
        List<ScheduleDao.CourseWithMeetings> courses) {
      name = timetable.name;
      description = timetable.description;
      startDate = timetable.startDate;
      totalWeeks = timetable.totalWeeks;
      weekStartDay = timetable.weekStartDay;
      accentColor = timetable.accentColor;
      iconKey = timetable.iconKey;
      presetName = preset.name;
      presetTotalWeeks = preset.totalWeeks;

      List<PeriodSnapshot> periodSnapshots = new ArrayList<>();
      for (TimetablePresetPeriodEntity period :
          copyAndSort(periods, Comparator.comparingInt(item -> item == null ? 0 : item.number))) {
        if (period == null)
          throw new ExportException("Timetable contains an invalid preset period");
        periodSnapshots.add(new PeriodSnapshot(period));
      }
      this.periods = Collections.unmodifiableList(periodSnapshots);

      List<CourseSnapshot> courseSnapshots = new ArrayList<>();
      for (ScheduleDao.CourseWithMeetings course :
          copyAndSort(
              courses,
              Comparator.comparingLong(
                  item -> item == null || item.course == null ? 0L : item.course.id))) {
        if (course == null || course.course == null) {
          throw new ExportException("Timetable contains an invalid course");
        }
        courseSnapshots.add(new CourseSnapshot(course));
      }
      this.courses = Collections.unmodifiableList(courseSnapshots);
    }

    private static ExportSnapshot from(
        TimetableEntity timetable,
        TimetablePresetEntity preset,
        List<TimetablePresetPeriodEntity> periods,
        List<ScheduleDao.CourseWithMeetings> courses) {
      return new ExportSnapshot(timetable, preset, periods, courses);
    }
  }

  private static final class PeriodSnapshot {
    private final int number;
    private final String startTime;
    private final String endTime;

    private PeriodSnapshot(TimetablePresetPeriodEntity period) {
      number = period.number;
      startTime = period.startTime;
      endTime = period.endTime;
    }
  }

  private static final class CourseSnapshot {
    private final String name;
    private final String color;
    private final Double credit;
    private final String category;
    private final String defaultTeacher;
    private final String defaultLocation;
    private final String remarks;
    private final List<MeetingSnapshot> meetings;

    private CourseSnapshot(ScheduleDao.CourseWithMeetings value) {
      CourseEntity course = value.course;
      name = course.name;
      color = course.color;
      credit = course.credit;
      category = course.category;
      defaultTeacher = course.defaultTeacher;
      defaultLocation = course.defaultLocation;
      remarks = course.remarks;

      List<MeetingSnapshot> meetingSnapshots = new ArrayList<>();
      for (ScheduleDao.MeetingWithWeeks meeting :
          copyAndSort(
              value.meetings,
              Comparator.comparingLong(
                  item -> item == null || item.meeting == null ? 0L : item.meeting.id))) {
        if (meeting == null || meeting.meeting == null) {
          throw new ExportException("Timetable contains an invalid meeting");
        }
        meetingSnapshots.add(new MeetingSnapshot(meeting));
      }
      meetings = Collections.unmodifiableList(meetingSnapshots);
    }
  }

  private static final class MeetingSnapshot {
    private final int dayOfWeek;
    private final String mode;
    private final Integer startPeriod;
    private final Integer endPeriod;
    private final String startTime;
    private final String endTime;
    private final String teacher;
    private final String location;
    private final String remarks;
    private final List<Integer> weeks;

    private MeetingSnapshot(ScheduleDao.MeetingWithWeeks value) {
      CourseMeetingEntity meeting = value.meeting;
      dayOfWeek = meeting.dayOfWeek;
      mode = meeting.mode;
      startPeriod = meeting.startPeriod;
      endPeriod = meeting.endPeriod;
      startTime = meeting.startTime;
      endTime = meeting.endTime;
      teacher = meeting.teacher;
      location = meeting.location;
      remarks = meeting.remarks;

      List<Integer> weekNumbers = new ArrayList<>();
      for (MeetingWeekEntity week :
          copyAndSort(
              value.weeks, Comparator.comparingInt(item -> item == null ? 0 : item.weekNumber))) {
        if (week == null) throw new ExportException("Timetable contains an invalid meeting week");
        weekNumbers.add(week.weekNumber);
      }
      weekNumbers.sort(Integer::compareTo);
      weeks = Collections.unmodifiableList(weekNumbers);
    }
  }

  public static final class ExportException extends IllegalArgumentException {
    public ExportException(String message) {
      super(message);
    }

    ExportException(String message, Throwable cause) {
      super(message, cause);
    }
  }
}
