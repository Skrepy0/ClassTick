package com.skrepy.classtick.data.home;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.skrepy.classtick.data.local.MeetingWeekEntity;
import com.skrepy.classtick.data.local.TimetableEntity;
import java.util.Arrays;
import java.util.Collections;
import org.junit.Test;

public class TimetableHomeRepositoryTest {
  @Test
  public void allWeeksPrefersCurrentWeekEvenWhenItAppearsLast() {
    assertEquals(
        Integer.valueOf(18),
        TimetableHomeRepository.displayWeek(
            Arrays.asList(
                new MeetingWeekEntity(1, 1),
                new MeetingWeekEntity(1, 9),
                new MeetingWeekEntity(1, 18)),
            18));
  }

  @Test
  public void nonCurrentCourseKeepsFirstConfiguredWeekAndEmptyMeetingStaysHidden() {
    assertEquals(
        Integer.valueOf(9),
        TimetableHomeRepository.displayWeek(
            Arrays.asList(new MeetingWeekEntity(1, 9), new MeetingWeekEntity(1, 1)), 2));
    assertNull(TimetableHomeRepository.displayWeek(Collections.emptyList(), 2));
  }

  @Test
  public void replacementIsTrueWhenNoPreferredTimetableWasProvided() {
    assertTrue(TimetableHomeRepository.didReplacePreferredTimetable(null, timetable(7L)));
  }

  @Test
  public void replacementIsFalseWhenPreferredTimetableWasSelected() {
    assertFalse(TimetableHomeRepository.didReplacePreferredTimetable(7L, timetable(7L)));
  }

  @Test
  public void replacementIsTrueWhenRepositoryFallsBackToAnotherTimetable() {
    assertTrue(TimetableHomeRepository.didReplacePreferredTimetable(3L, timetable(7L)));
  }

  @Test
  public void replacementIsFalseWhenNoTimetableIsAvailable() {
    assertFalse(TimetableHomeRepository.didReplacePreferredTimetable(3L, null));
  }

  private static TimetableEntity timetable(long id) {
    return new TimetableEntity(
        id, "Test", null, "2026-01-01", 18, 1, null, null, false, null, null, 0L, 0L);
  }
}
