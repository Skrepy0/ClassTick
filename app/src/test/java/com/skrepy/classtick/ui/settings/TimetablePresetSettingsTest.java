package com.skrepy.classtick.ui.settings;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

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
}
