package com.skrepy.classtick.ui.home;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import com.skrepy.classtick.data.local.CourseMeetingEntity;
import org.junit.Test;

public class CourseBlockDisplayRulesTest {
  @Test
  public void prefixesNonBlankLocationWithAt() {
    assertEquals("@Room 101", CourseBlockDisplayRules.formatLocation("Room 101"));
    assertEquals("@Room 101", CourseBlockDisplayRules.formatLocation("  Room 101  "));
    assertEquals("", CourseBlockDisplayRules.formatLocation("  "));
    assertEquals("", CourseBlockDisplayRules.formatLocation(null));
  }

  @Test
  public void hidesPresetPeriodDetailsInsideCourseBlock() {
    assertNull(
        CourseBlockDisplayRules.formatTime("PERIODS", "第 7–8 节", "08:00–09:40", "08:00", "09:40"));
  }

  @Test
  public void showsClockRangeForCustomTimeCourse() {
    assertEquals(
        "08:00–09:40",
        CourseBlockDisplayRules.formatTime(
            CourseMeetingEntity.MODE_CLOCK_RANGE, null, null, "08:00", "09:40"));
  }
}
