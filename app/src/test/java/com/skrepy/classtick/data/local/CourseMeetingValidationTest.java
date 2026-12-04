package com.skrepy.classtick.data.local;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class CourseMeetingValidationTest {
  @Test
  public void periodsMeetingRejectsClockRangeValues() {
    CourseMeetingEntity meeting =
        new CourseMeetingEntity(
            1, 1, 2, CourseMeetingEntity.MODE_PERIODS, 1, 2, "09:00", "10:00", "教师", "教室", null);

    assertFalse(meeting.hasValidSchedule());
  }

  @Test
  public void clockRangeMeetingRequiresClockRangeValues() {
    CourseMeetingEntity meeting =
        new CourseMeetingEntity(
            2,
            1,
            5,
            CourseMeetingEntity.MODE_CLOCK_RANGE,
            null,
            null,
            "09:00",
            "10:30",
            "教师",
            "教室",
            null);

    assertTrue(meeting.hasValidSchedule());
  }

  @Test
  public void clockRangeMeetingRejectsMalformedOrReversedTime() {
    CourseMeetingEntity malformed =
        new CourseMeetingEntity(
            3,
            1,
            5,
            CourseMeetingEntity.MODE_CLOCK_RANGE,
            null,
            null,
            "9:00",
            "10:30",
            null,
            null,
            null);
    CourseMeetingEntity reversed =
        new CourseMeetingEntity(
            4,
            1,
            5,
            CourseMeetingEntity.MODE_CLOCK_RANGE,
            null,
            null,
            "11:00",
            "10:30",
            null,
            null,
            null);

    assertFalse(malformed.hasValidSchedule());
    assertFalse(reversed.hasValidSchedule());
  }
}
