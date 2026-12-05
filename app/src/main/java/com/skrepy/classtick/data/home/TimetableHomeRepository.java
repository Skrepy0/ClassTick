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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class TimetableHomeRepository {
  private static final String[] BUILT_IN_PERIOD_TIMES = {
    "08:00–08:45",
    "08:55–09:40",
    "10:00–10:45",
    "10:55–11:40",
    "14:30–15:15",
    "15:15–16:00",
    "16:10–16:55",
    "16:55–17:40",
    "19:00–19:45",
    "19:55–20:40",
    "20:50–21:35",
    "21:35–22:20"
  };

  @FunctionalInterface
  public interface Creator {
    long createTimetable(String name, String startDate, int totalWeeks);
  }

  @FunctionalInterface
  public interface Loader {
    TimetableHomeSnapshot load(@Nullable Long preferredTimetableId, int requestedWeek);

    default TimetableHomeSnapshot loadAll(@Nullable Long preferredTimetableId, int requestedWeek) {
      return load(preferredTimetableId, requestedWeek);
    }
  }

  private final ScheduleDao scheduleDao;

  public TimetableHomeRepository(ScheduleDao scheduleDao) {
    this.scheduleDao = scheduleDao;
  }

  public TimetableHomeSnapshot load(@Nullable Long preferredTimetableId, int requestedWeek) {
    return loadInternal(preferredTimetableId, requestedWeek, false);
  }

  public TimetableHomeSnapshot loadAll(@Nullable Long preferredTimetableId, int requestedWeek) {
    return loadInternal(preferredTimetableId, requestedWeek, true);
  }

  private TimetableHomeSnapshot loadInternal(
      @Nullable Long preferredTimetableId, int requestedWeek, boolean includeAllWeeks) {
    TimetableEntity timetable = findUsableTimetable(preferredTimetableId);
    boolean replacedPreferredTimetable =
        timetable != null
            && (preferredTimetableId == null || timetable.id != preferredTimetableId.longValue());
    if (timetable == null) {
      return new TimetableHomeSnapshot(
          null, 1, new ArrayList<>(), new ArrayList<>(), replacedPreferredTimetable);
    }

    int weekNumber = clampWeek(requestedWeek, timetable.totalWeeks);
    List<TimetablePresetPeriodEntity> presetPeriods = loadPresetPeriods(timetable);
    Map<Integer, PeriodEntity> periodsByNumber = indexPeriodsForTimetable(timetable, presetPeriods);
    List<ScheduleEntry> entries = new ArrayList<>();
    Map<String, ScheduleEntry> mergedEntries = includeAllWeeks ? new LinkedHashMap<>() : null;
    for (ScheduleDao.CourseWithMeetings courseWithMeetings :
        scheduleDao.findCoursesWithMeetingsForTimetable(timetable.id)) {
      for (ScheduleDao.MeetingWithWeeks meetingWithWeeks : courseWithMeetings.meetings) {
        if (includeAllWeeks) {
          for (com.skrepy.classtick.data.local.MeetingWeekEntity week : meetingWithWeeks.weeks) {
            ScheduleEntry entry =
                toScheduleEntry(
                    courseWithMeetings, meetingWithWeeks, week.weekNumber, periodsByNumber);
            String key = buildVisualEntryKey(entry);
            ScheduleEntry previous = mergedEntries.get(key);
            if (previous == null
                || (previous.weekNumber != weekNumber && week.weekNumber == weekNumber)) {
              mergedEntries.put(key, entry);
            }
          }
        } else {
          if (!containsWeek(meetingWithWeeks.weeks, weekNumber)) {
            continue;
          }
          entries.add(
              toScheduleEntry(courseWithMeetings, meetingWithWeeks, weekNumber, periodsByNumber));
        }
      }
    }
    if (includeAllWeeks) {
      entries.addAll(mergedEntries.values());
    }
    return new TimetableHomeSnapshot(
        timetable, weekNumber, entries, presetPeriods, replacedPreferredTimetable);
  }

  private static String buildVisualEntryKey(ScheduleEntry entry) {
    return entry.courseId
        + "|"
        + entry.dayOfWeek
        + "|"
        + entry.timeMode
        + "|"
        + String.valueOf(entry.startPeriod)
        + "|"
        + String.valueOf(entry.endPeriod)
        + "|"
        + String.valueOf(entry.startTime)
        + "|"
        + String.valueOf(entry.endTime)
        + "|"
        + String.valueOf(entry.teacher)
        + "|"
        + String.valueOf(entry.location)
        + "|"
        + String.valueOf(entry.remarks);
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
    if (preferredTimetableId != null) {
      TimetableEntity preferred = scheduleDao.findTimetableById(preferredTimetableId);
      if (preferred != null && preferred.deletedAt == null && !preferred.archived) {
        return preferred;
      }
    }
    return scheduleDao.findFirstAvailableTimetable();
  }

  private static int clampWeek(int requestedWeek, int totalWeeks) {
    if (totalWeeks <= 0) {
      return 1;
    }
    return Math.max(1, Math.min(requestedWeek, totalWeeks));
  }

  private List<TimetablePresetPeriodEntity> loadPresetPeriods(TimetableEntity timetable) {
    List<PeriodEntity> timetablePeriods = scheduleDao.findPeriodsForTimetable(timetable.id);
    if (!timetablePeriods.isEmpty()) {
      List<TimetablePresetPeriodEntity> result = new ArrayList<>(timetablePeriods.size());
      for (PeriodEntity period : timetablePeriods) {
        result.add(
            new TimetablePresetPeriodEntity(
                0L, timetable.presetId, period.number, period.startTime, period.endTime));
      }
      return result;
    }
    if (timetable.presetId <= 0) {
      return new ArrayList<>();
    }
    TimetablePresetEntity preset = scheduleDao.findPresetById(timetable.presetId);
    List<TimetablePresetPeriodEntity> storedPeriods =
        scheduleDao.findPresetPeriods(timetable.presetId);
    if (preset != null
        && preset.builtIn
        && (storedPeriods.isEmpty() || isLegacyBuiltInPeriods(storedPeriods))) {
      return builtInPeriods(preset.id);
    }
    return storedPeriods;
  }

  private static boolean isLegacyBuiltInPeriods(List<TimetablePresetPeriodEntity> periods) {
    if (periods.size() != 12) {
      return false;
    }
    for (int index = 0; index < periods.size(); index++) {
      int start = 8 * 60 + index * 50;
      int end = start + 45;
      TimetablePresetPeriodEntity period = periods.get(index);
      if (period == null
          || period.number != index + 1
          || !clock(start).equals(period.startTime)
          || !clock(end).equals(period.endTime)) {
        return false;
      }
    }
    return true;
  }

  private static String clock(int minutes) {
    return String.format(Locale.ROOT, "%02d:%02d", minutes / 60, minutes % 60);
  }

  private static List<TimetablePresetPeriodEntity> builtInPeriods(long presetId) {
    List<TimetablePresetPeriodEntity> result = new ArrayList<>(BUILT_IN_PERIOD_TIMES.length);
    for (int index = 0; index < BUILT_IN_PERIOD_TIMES.length; index++) {
      String[] range = BUILT_IN_PERIOD_TIMES[index].split("–", -1);
      result.add(new TimetablePresetPeriodEntity(0L, presetId, index + 1, range[0], range[1]));
    }
    return result;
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
        courseWithMeetings.course.category,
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
