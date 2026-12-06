package com.skrepy.classtick.data.home;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.skrepy.classtick.data.local.TimetableEntity;
import org.junit.Test;

public class TimetableHomeRepositoryTest {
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
