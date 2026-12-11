package com.skrepy.classtick.ui.home;

import static org.junit.Assert.assertEquals;

import com.skrepy.classtick.data.home.ScheduleEntry;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import org.junit.Test;

public class CourseDetailSheetControllerTest {
  @Test
  public void selectsFirstEntryMatchingRenderedWeek() {
    List<ScheduleEntry> entries = Arrays.asList(entry(1L, 2), entry(2L, 4), entry(3L, 2));

    assertEquals(0, CourseDetailSheetController.selectedIndex(entries, 2));
    assertEquals(1, CourseDetailSheetController.selectedIndex(entries, 4));
  }

  @Test
  public void fallsBackToFirstEntryWhenRenderedWeekIsAbsent() {
    assertEquals(
        0, CourseDetailSheetController.selectedIndex(Arrays.asList(entry(1L, 2), entry(2L, 4)), 7));
    assertEquals(0, CourseDetailSheetController.selectedIndex(Collections.emptyList(), 7));
  }

  @Test
  public void formatsEntryTimeUsingAvailableFields() {
    assertEquals(
        "P1  08:00–09:00",
        CourseDetailSheetController.formatEntryTime(
            entryWithTime("P1", "08:00–09:00", null, null)));
    assertEquals(
        "P1", CourseDetailSheetController.formatEntryTime(entryWithTime("P1", null, null, null)));
    assertEquals(
        "08:00–09:00",
        CourseDetailSheetController.formatEntryTime(entryWithTime(null, null, "08:00", "09:00")));
    assertEquals(
        "", CourseDetailSheetController.formatEntryTime(entryWithTime(null, null, null, null)));
  }

  @Test
  public void formatsConfiguredWeeksAsCompactRanges() {
    ScheduleEntry entry =
        new ScheduleEntry(
            1L,
            "Course",
            "#123456",
            null,
            null,
            null,
            null,
            7,
            1,
            "PERIODS",
            1,
            2,
            null,
            null,
            null,
            null,
            Arrays.asList(1, 2, 3, 4, 5, 7, 8, 10));

    assertEquals("1-5, 7-8, 10", CourseDetailSheetController.formatEntryWeekRange(entry));
  }

  private static ScheduleEntry entry(long id, int week) {
    return new ScheduleEntry(
        id,
        "Course " + id,
        "#123456",
        null,
        null,
        null,
        week,
        1,
        "PERIODS",
        1,
        2,
        null,
        null,
        null,
        null);
  }

  private static ScheduleEntry entryWithTime(
      String periodLabel, String displayTime, String startTime, String endTime) {
    return new ScheduleEntry(
        1L,
        "Course",
        "#123456",
        null,
        null,
        null,
        1,
        1,
        "CLOCK",
        null,
        null,
        startTime,
        endTime,
        periodLabel,
        displayTime);
  }
}
