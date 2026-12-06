package com.skrepy.classtick.data.settings;

import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import com.skrepy.classtick.data.local.TimetablePresetEntity;
import java.util.Arrays;
import java.util.Collections;
import org.junit.Test;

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
        () ->
            repository.createPreset(
                "午间",
                16,
                Arrays.asList(
                    new TimetablePresetRepository.PeriodDraft(1, "08:00", "08:45"),
                    new TimetablePresetRepository.PeriodDraft(3, "09:00", "09:45"))));
    assertThrows(
        IllegalArgumentException.class,
        () ->
            repository.createPreset(
                "午间",
                16,
                Collections.singletonList(
                    new TimetablePresetRepository.PeriodDraft(1, "09:00", "08:45"))));
    assertTrue(new TimetablePresetRepository.PeriodDraft(1, "08:00", "08:45").hasValidTimeRange());
  }

  @Test
  public void rejectsWeekReductionBelowExistingMeetingWeek() {
    assertThrows(
        IllegalArgumentException.class,
        () -> TimetablePresetRepository.validateReferencedWeeks(8, 16));
    TimetablePresetRepository.validateReferencedWeeks(16, 16);
    TimetablePresetRepository.validateReferencedWeeks(8, null);
  }

  @Test
  public void deletionRejectsBuiltInPreset() {
    TimetablePresetEntity builtIn = preset(1L, "默认", true);

    assertThrows(
        IllegalArgumentException.class,
        () ->
            TimetablePresetRepository.validateDeletionRequest(
                Collections.singletonList(builtIn),
                Collections.emptyList(),
                Collections.singletonList(1L)));
  }

  @Test
  public void deletionRejectsReferencedPreset() {
    TimetablePresetEntity userPreset = preset(2L, "晚间", false);

    assertThrows(
        IllegalArgumentException.class,
        () ->
            TimetablePresetRepository.validateDeletionRequest(
                Collections.singletonList(userPreset),
                Collections.singletonList(2L),
                Collections.singletonList(2L)));
  }

  @Test
  public void mixedBatchDeletionIsRejectedBeforeAnyDeletion() {
    TimetablePresetEntity deletable = preset(2L, "晚间", false);
    TimetablePresetEntity builtIn = preset(1L, "默认", true);

    assertThrows(
        IllegalArgumentException.class,
        () ->
            TimetablePresetRepository.validateDeletionRequest(
                Arrays.asList(deletable, builtIn), Collections.emptyList(), Arrays.asList(2L, 1L)));
  }

  private static TimetablePresetEntity preset(long id, String name, boolean builtIn) {
    return new TimetablePresetEntity(id, name, 16, builtIn, 1L, 1L);
  }
}
