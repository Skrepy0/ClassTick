package com.skrepy.classtick.data.home;

import androidx.annotation.Nullable;
import com.skrepy.classtick.data.local.CourseMeetingEntity;
import com.skrepy.classtick.data.local.PeriodEntity;
import com.skrepy.classtick.data.local.ScheduleDao;
import com.skrepy.classtick.data.local.TimetableEntity;
import com.skrepy.classtick.data.local.TimetablePresetEntity;
import com.skrepy.classtick.data.local.TimetablePresetPeriodEntity;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class TimetableHomeRepository {
  @FunctionalInterface
  public interface Creator {
    long createTimetable(String name, String startDate, int totalWeeks);
  }

  @FunctionalInterface
  public interface Loader {
    TimetableHomeSnapshot load(@Nullable Long preferredTimetableId, int requestedWeek);
  }

  private final ScheduleDao scheduleDao;

  public TimetableHomeRepository(ScheduleDao scheduleDao) {
    this.scheduleDao = scheduleDao;
  }

  public TimetableHomeSnapshot load(@Nullable Long preferredTimetableId, int requestedWeek) {
    TimetableEntity timetable = findUsableTimetable(preferredTimetableId);
    boolean replacedPreferredTimetable =
        timetable != null
            && (preferredTimetableId == null || timetable.id != preferredTimetableId.longValue());
    if (timetable == null) {
      return new TimetableHomeSnapshot(null, 1, new ArrayList<>(), new ArrayList<>(), replacedPreferredTimetable);
    }

    int weekNumber = clampWeek(requestedWeek, timetable.totalWeeks);
    List<TimetablePresetPeriodEntity> presetPeriods = loadPresetPeriods(timetable);
    Map<Integer, PeriodEntity> periodsByNumber = indexPeriodsForTimetable(timetable, presetPeriods);
    List<ScheduleEntry> entries = new ArrayList<>();
    for (ScheduleDao.CourseWithMeetings courseWithMeetings :
        scheduleDao.findCoursesWithMeetingsForTimetable(timetable.id)) {
      for (ScheduleDao.MeetingWithWeeks meetingWithWeeks : courseWithMeetings.meetings) {
        if (!containsWeek(meetingWithWeeks.weeks, weekNumber)) {
          continue;
        }
        entries.add(
            toScheduleEntry(courseWithMeetings, meetingWithWeeks, weekNumber, periodsByNumber));
      }
    }
    return new TimetableHomeSnapshot(
        timetable, weekNumber, entries, presetPeriods, replacedPreferredTimetable);
  }

  public long createTimetable(String name, String startDate, int totalWeeks) {
    if (name == null || name.trim().isEmpty() || startDate == null || totalWeeks <= 0) {
      throw new IllegalArgumentException("Invalid timetable");
    }
    TimetablePresetEntity preset = scheduleDao.findBuiltInPreset();
    if (preset == null) {
      throw new IllegalStateException("No built-in timetable preset");
    }
    long now = System.currentTimeMillis();
    return scheduleDao.insertTimetable(
        new TimetableEntity(
            0,
            preset.id,
            name.trim(),
            null,
            startDate,
            totalWeeks,
            1,
            null,
            null,
            false,
            null,
            null,
            now,
            now));
  }

  private TimetableEntity findUsableTimetable(@Nullable Long preferredTimetableId) {
    if (preferredTimetableId == null) {
      return null;
    }
    TimetableEntity preferred = scheduleDao.findTimetableById(preferredTimetableId);
    if (preferred != null && preferred.deletedAt == null && !preferred.archived) {
      return preferred;
    }
    return null;
  }

  private static int clampWeek(int requestedWeek, int totalWeeks) {
    if (totalWeeks <= 0) {
      return 1;
    }
    return Math.max(1, Math.min(requestedWeek, totalWeeks));
  }

  private List<TimetablePresetPeriodEntity> loadPresetPeriods(TimetableEntity timetable) {
    return timetable.presetId > 0 ? scheduleDao.findPresetPeriods(timetable.presetId) : new ArrayList<>();
  }

  private Map<Integer, PeriodEntity> indexPeriodsForTimetable(
      TimetableEntity timetable, List<TimetablePresetPeriodEntity> presetPeriods) {
    if (presetPeriods.isEmpty()) {
      return indexPeriods(scheduleDao.findPeriodsForTimetable(timetable.id));
    }
    Map<Integer, PeriodEntity> result = new HashMap<>();
    for (TimetablePresetPeriodEntity period : presetPeriods) {
      result.put(
          period.number,
          new PeriodEntity(
              0L,
              timetable.id,
              period.number,
              String.valueOf(period.number),
              period.startTime,
              period.endTime,
              null,
              true));
    }
    return result;
  }

  private static Map<Integer, PeriodEntity> indexPeriods(List<PeriodEntity> periods) {
    Map<Integer, PeriodEntity> result = new HashMap<>();
    for (PeriodEntity period : periods) {
      result.put(period.number, period);
    }
    return result;
  }

  private static boolean containsWeek(
      List<com.skrepy.classtick.data.local.MeetingWeekEntity> weeks, int weekNumber) {
    for (com.skrepy.classtick.data.local.MeetingWeekEntity week : weeks) {
      if (week.weekNumber == weekNumber) {
        return true;
      }
    }
    return false;
  }

  private static ScheduleEntry toScheduleEntry(
      ScheduleDao.CourseWithMeetings courseWithMeetings,
      ScheduleDao.MeetingWithWeeks meetingWithWeeks,
      int weekNumber,
      Map<Integer, PeriodEntity> periodsByNumber) {
    CourseMeetingEntity meeting = meetingWithWeeks.meeting;
    String periodLabel = null;
    String displayTime = null;
    if (CourseMeetingEntity.MODE_PERIODS.equals(meeting.mode)
        && meeting.startPeriod != null
        && meeting.endPeriod != null) {
      PeriodEntity startPeriod = periodsByNumber.get(meeting.startPeriod);
      PeriodEntity endPeriod = periodsByNumber.get(meeting.endPeriod);
      periodLabel =
          buildPeriodLabel(meeting.startPeriod, meeting.endPeriod, startPeriod, endPeriod);
      displayTime = buildDisplayTime(startPeriod, endPeriod);
    } else if (CourseMeetingEntity.MODE_CLOCK_RANGE.equals(meeting.mode)) {
      displayTime = buildDisplayTime(meeting.startTime, meeting.endTime);
    }
    return new ScheduleEntry(
        courseWithMeetings.course.id,
        courseWithMeetings.course.name,
        courseWithMeetings.course.color,
        meeting.teacher != null ? meeting.teacher : courseWithMeetings.course.defaultTeacher,
        meeting.location != null ? meeting.location : courseWithMeetings.course.defaultLocation,
        meeting.remarks != null ? meeting.remarks : courseWithMeetings.course.remarks,
        weekNumber,
        meeting.dayOfWeek,
        meeting.mode,
        meeting.startPeriod,
        meeting.endPeriod,
        meeting.startTime,
        meeting.endTime,
        periodLabel,
        displayTime);
  }

  @Nullable
  private static String buildPeriodLabel(
      int startNumber, int endNumber, @Nullable PeriodEntity start, @Nullable PeriodEntity end) {
    if (start != null && end != null && start.label != null && end.label != null) {
      return start.label + "–" + end.label;
    }
    return startNumber + "–" + endNumber;
  }

  @Nullable
  private static String buildDisplayTime(@Nullable PeriodEntity start, @Nullable PeriodEntity end) {
    if (start == null || end == null) {
      return null;
    }
    return buildDisplayTime(start.startTime, end.endTime);
  }

  @Nullable
  private static String buildDisplayTime(@Nullable String start, @Nullable String end) {
    if (start == null || end == null) {
      return null;
    }
    return start + "–" + end;
  }
}
