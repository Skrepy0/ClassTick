package com.skrepy.classtick.ui.settings;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.skrepy.classtick.data.local.TimetablePresetPeriodEntity;
import com.skrepy.classtick.data.settings.TimetablePresetRepository;
import java.util.Arrays;
import java.util.List;
import org.junit.Test;

public class TimetablePresetSettingsTest {
  @Test
  public void newPresetEditorStartsWithReferenceSchedule() {
    assertEquals(12, SettingsDetailActivity.defaultPeriodDrafts().size());
    assertEquals(1, SettingsDetailActivity.defaultPeriodDrafts().get(0).number);
    assertEquals("08:00", SettingsDetailActivity.defaultPeriodDrafts().get(0).startTime);
    assertEquals("08:45", SettingsDetailActivity.defaultPeriodDrafts().get(0).endTime);
    assertTrue(SettingsDetailActivity.defaultPeriodDrafts().get(11).number == 12);
  }

  @Test
  public void fixedDurationIsInferredOnlyForEqualPositiveDurations() {
    SettingsDetailActivity.FixedDurationState equal =
        SettingsDetailActivity.inferFixedDuration(
            Arrays.asList(period(1, "08:00", "08:45"), period(2, "08:50", "09:35")));
    SettingsDetailActivity.FixedDurationState mixed =
        SettingsDetailActivity.inferFixedDuration(
            Arrays.asList(period(1, "08:00", "08:45"), period(2, "08:50", "09:40")));

    assertTrue(equal.enabled);
    assertEquals(45, equal.minutes);
    assertFalse(mixed.enabled);
  }

  @Test
  public void fixedDurationEndRejectsOverflowPastMidnight() {
    assertEquals("09:15", SettingsDetailActivity.updateFixedEnd("08:30", 45));
    assertNull(SettingsDetailActivity.updateFixedEnd("23:30", 45));
    assertNull(SettingsDetailActivity.updateFixedEnd("invalid", 45));
  }

  @Test
  public void defaultPeriodsUseTheConfiguredDailySchedule() {
    List<TimetablePresetRepository.PeriodDraft> periods =
        SettingsDetailActivity.defaultPeriodDrafts();
    assertEquals("08:55", periods.get(1).startTime);
    assertEquals("09:40", periods.get(1).endTime);
    assertEquals("10:00", periods.get(2).startTime);
    assertEquals("10:45", periods.get(2).endTime);
  }

  private static TimetablePresetPeriodEntity period(int number, String start, String end) {
    return new TimetablePresetPeriodEntity(0L, 1L, number, start, end);
  }
}
