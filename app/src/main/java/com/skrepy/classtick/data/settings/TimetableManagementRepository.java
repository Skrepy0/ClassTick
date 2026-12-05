package com.skrepy.classtick.data.settings;

import com.skrepy.classtick.data.local.CourseEntity;
import com.skrepy.classtick.data.local.CourseMeetingEntity;
import com.skrepy.classtick.data.local.ScheduleDao;
import com.skrepy.classtick.data.local.TimetableEntity;
import com.skrepy.classtick.data.local.TimetablePresetEntity;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;

/** Business operations used by the timetable and course settings screens. */
public final class TimetableManagementRepository {
  private final ScheduleDao dao;

  public TimetableManagementRepository(ScheduleDao dao) {
    this.dao = dao;
  }

  public List<TimetableEntity> listTimetables() {
    return dao.findAllTimetables();
  }

  public void deleteTimetables(List<Long> ids) {
    deleteTimetables(ids, -1);
  }

  public void deleteTimetables(List<Long> ids, long protectedTimetableId) {
    if (ids == null || ids.isEmpty()) throw new IllegalArgumentException("No timetables selected");
    List<TimetableEntity> rows = new java.util.ArrayList<>();
    long now = System.currentTimeMillis();
    long purgeAt = now + 30L * 24L * 60L * 60L * 1000L;
    for (Long id : ids) {
      if (id == null || id == protectedTimetableId) {
        throw new IllegalArgumentException("Protected timetable");
      }
      TimetableEntity timetable = getTimetable(id);
      timetable.deletedAt = now;
      timetable.purgeAt = purgeAt;
      timetable.archived = true;
      timetable.updatedAt = now;
      rows.add(timetable);
    }
    if (dao.updateTimetables(rows) != rows.size()) {
      throw new IllegalArgumentException("Unknown timetable");
    }
  }

  public TimetableEntity getTimetable(long id) {
    TimetableEntity timetable = dao.findTimetableById(id);
    if (timetable == null || timetable.deletedAt != null) {
      throw new IllegalArgumentException("Unknown timetable");
    }
    return timetable;
  }

  public long createTimetable(String name) {
    String cleanName = requireName(name);
    TimetablePresetEntity preset = dao.findBuiltInPreset();
    if (preset == null) throw new IllegalStateException("No built-in timetable preset");
    long now = System.currentTimeMillis();
    String monday = LocalDate.now().with(java.time.DayOfWeek.MONDAY).toString();
    TimetableEntity entity =
        new TimetableEntity(
            0,
            preset.id,
            cleanName,
            null,
            monday,
            preset.totalWeeks,
            1,
            null,
            null,
            false,
            null,
            null,
            now,
            now);
    return dao.insertTimetable(entity);
  }

  public void updateTimetable(
      long id, String name, String description, String startDate, long presetId) {
    TimetableEntity timetable = getTimetable(id);
    timetable.name = requireName(name);
    timetable.description = emptyToNull(description);
    timetable.startDate = validateDate(startDate);
    TimetablePresetEntity preset = dao.findPresetById(presetId);
    if (preset == null) throw new IllegalArgumentException("Unknown preset");
    int periodCount = dao.findPresetPeriods(presetId).size();
    if (dao.countPeriodMeetingsOutsidePreset(id, periodCount) > 0) {
      throw new IllegalArgumentException("Preset has too few periods for existing meetings");
    }
    if (dao.countMeetingWeeksOutsideTotalWeeks(id, preset.totalWeeks) > 0) {
      throw new IllegalArgumentException("Preset has too few weeks for existing meetings");
    }
    timetable.totalWeeks = preset.totalWeeks;
    timetable.presetId = presetId;
    timetable.updatedAt = System.currentTimeMillis();
    if (dao.updateTimetable(timetable) == 0)
      throw new IllegalArgumentException("Unknown timetable");
  }

  public List<ScheduleDao.CourseWithMeetings> listCourses(long timetableId) {
    getTimetable(timetableId);
    return dao.findCoursesWithMeetingsForTimetable(timetableId);
  }

  public ScheduleDao.CourseWithMeetings getCourse(long courseId) {
    ScheduleDao.CourseWithMeetings result = dao.findCourseWithMeetings(courseId);
    if (result == null) throw new IllegalArgumentException("Unknown course");
    return result;
  }

  public long saveCourse(
      CourseEntity course,
      List<CourseMeetingEntity> meetings,
      List<List<Integer>> weeksByMeeting,
      int totalWeeks) {
    if (course == null
        || course.name == null
        || course.name.trim().isEmpty()
        || course.name.trim().length() > 120
        || !course.hasValidColor()) {
      throw new IllegalArgumentException("Invalid course details");
    }
    if (meetings == null
        || meetings.isEmpty()
        || weeksByMeeting == null
        || meetings.size() != weeksByMeeting.size()) {
      throw new IllegalArgumentException("Add at least one class meeting");
    }
    for (List<Integer> weeks : weeksByMeeting) {
      if (weeks == null || weeks.isEmpty())
        throw new IllegalArgumentException("Select class weeks");
      for (Integer week : weeks) {
        if (week == null || week < 1 || week > totalWeeks) {
          throw new IllegalArgumentException("Week is outside the timetable range");
        }
      }
    }
    course.name = course.name.trim();
    course.updatedAt = System.currentTimeMillis();
    if (course.createdAt == 0) course.createdAt = course.updatedAt;
    return dao.saveCourse(course, meetings, weeksByMeeting);
  }

  static String validateDate(String value) {
    try {
      LocalDate date = LocalDate.parse(value);
      if (date.getDayOfWeek() != java.time.DayOfWeek.MONDAY) {
        throw new IllegalArgumentException("Start date must be a Monday");
      }
      return date.toString();
    } catch (DateTimeParseException | NullPointerException error) {
      throw new IllegalArgumentException("Enter a valid start date (yyyy-MM-dd)");
    }
  }

  private static String requireName(String name) {
    if (name == null || name.trim().isEmpty() || name.trim().length() > 80) {
      throw new IllegalArgumentException("Timetable name must contain 1–80 characters");
    }
    return name.trim();
  }

  private static String emptyToNull(String value) {
    return value == null || value.trim().isEmpty() ? null : value.trim();
  }
}
