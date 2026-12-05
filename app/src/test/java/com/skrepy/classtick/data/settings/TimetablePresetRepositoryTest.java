package com.skrepy.classtick.data.settings;

import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;

public class TimetablePresetRepositoryTest {
  @Test
  public void rejectsBlankNamesAndInvalidWeekCountsBeforeDatabaseAccess() {
    TimetablePresetRepository repository = new TimetablePresetRepository(null);
    TimetablePresetRepository.PeriodDraft period =
        new TimetablePresetRepository.PeriodDraft(1, "08:00", "08:45");

    assertThrows(
        IllegalArgumentException.class,
        () -> repository.createPreset(" ", 16, Collections.singletonList(period)));
    assertThrows(
        IllegalArgumentException.class,
        () -> repository.createPreset("午间", 0, Collections.singletonList(period)));
    assertThrows(
        IllegalArgumentException.class,
        () -> repository.createPreset("午间", 53, Collections.singletonList(period)));
  }

  @Test
  public void requiresContiguousPositivePeriodsWithValidClockRanges() {
    TimetablePresetRepository repository = new TimetablePresetRepository(null);

    assertThrows(
        IllegalArgumentException.class,
        () -> repository.createPreset(
            "午间", 16,
            Arrays.asList(
                new TimetablePresetRepository.PeriodDraft(1, "08:00", "08:45"),
                new TimetablePresetRepository.PeriodDraft(3, "09:00", "09:45"))));
    assertThrows(
        IllegalArgumentException.class,
        () -> repository.createPreset(
            "午间", 16,
            Collections.singletonList(
                new TimetablePresetRepository.PeriodDraft(1, "09:00", "08:45"))));
    assertTrue(
        new TimetablePresetRepository.PeriodDraft(1, "08:00", "08:45").hasValidTimeRange());
  }
}
