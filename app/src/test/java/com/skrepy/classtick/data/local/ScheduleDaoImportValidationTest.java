package com.skrepy.classtick.data.local;

import static org.junit.Assert.assertThrows;

import org.junit.Test;

public class ScheduleDaoImportValidationTest {
  @Test
  public void rejectsInvalidImportedCourseDetails() {
    CourseEntity course =
        new CourseEntity(0L, 0L, "", "not-a-color", null, null, null, null, null, 1L, 1L, false);

    assertThrows(IllegalArgumentException.class, () -> ScheduleDao.validateImportedCourse(course));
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
