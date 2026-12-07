package com.skrepy.classtick.data.local;

import static org.junit.Assert.assertThrows;

import java.util.ArrayList;
import java.util.Collections;
import org.junit.Test;

public class ScheduleDaoImportValidationTest {
  @Test
  public void rejectsInvalidImportedCourseDetails() {
    CourseEntity course =
        new CourseEntity(0L, 0L, "", "not-a-color", null, null, null, null, null, 1L, 1L, false);

    assertThrows(IllegalArgumentException.class, () -> ScheduleDao.validateImportedCourse(course));
  }

  @Test
  public void rejectsBundleWhenPresetWeeksDoNotMatchTimetable() {
    TimetablePresetEntity preset =
        new TimetablePresetEntity(0L, "Imported", 2, false, 1L, 1L);
    TimetablePresetPeriodEntity presetPeriod =
        new TimetablePresetPeriodEntity(0L, 0L, 1, "08:00", "08:50");
    TimetableEntity timetable =
        new TimetableEntity(
            0L,
            0L,
            "Schedule",
            null,
            "2026-09-07",
            1,
            1,
            null,
            null,
            false,
            null,
            null,
            1L,
            1L);
    PeriodEntity period =
        new PeriodEntity(0L, 0L, 1, null, "08:00", "08:50", null, true);

    assertThrows(
        IllegalArgumentException.class,
        () ->
            ScheduleDao.validateImportedBundle(
                preset,
                Collections.singletonList(presetPeriod),
                timetable,
                Collections.singletonList(period),
                new ArrayList<>(),
                new ArrayList<>(),
                new ArrayList<>()));
  }

  @Test
  public void rejectsBuiltInPresetBundle() {
    TimetablePresetEntity preset =
        new TimetablePresetEntity(0L, "Imported", 1, true, 1L, 1L);
    assertThrows(
        IllegalArgumentException.class,
        () ->
            ScheduleDao.validateImportedBundle(
                preset,
                Collections.singletonList(
                    new TimetablePresetPeriodEntity(0L, 0L, 1, "08:00", "08:50")),
                new TimetableEntity(
                    0L,
                    0L,
                    "Schedule",
                    null,
                    "2026-09-07",
                    1,
                    1,
                    null,
                    null,
                    false,
                    null,
                    null,
                    1L,
                    1L),
                Collections.singletonList(
                    new PeriodEntity(0L, 0L, 1, null, "08:00", "08:50", null, true)),
                new ArrayList<>(),
                new ArrayList<>(),
                new ArrayList<>()));
  }

  @Test
  public void rejectsInvalidImportedMeetingSchedule() {
    CourseMeetingEntity meeting =
        new CourseMeetingEntity(
            0L, 0L, 1, CourseMeetingEntity.MODE_PERIODS, 2, 1, null, null, null, null, null);

    assertThrows(
        IllegalArgumentException.class, () -> ScheduleDao.validateImportedMeeting(meeting));
  }
}
