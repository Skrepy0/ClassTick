package com.skrepy.classtick.ui.settings;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.skrepy.classtick.data.preferences.SchedulePreferences;
import org.junit.Test;

public class SettingsPreferencesTest {
  @Test
  public void localeModesMatchTheSettingsContract() {
    assertTrue(SchedulePreferences.isSupportedLocaleMode(SchedulePreferences.LOCALE_SYSTEM));
    assertTrue(SchedulePreferences.isSupportedLocaleMode(SchedulePreferences.LOCALE_ZH_CN));
    assertTrue(SchedulePreferences.isSupportedLocaleMode(SchedulePreferences.LOCALE_EN));
  }

  @Test
  public void unknownLocaleModeIsRejected() {
    assertFalse(SchedulePreferences.isSupportedLocaleMode("fr"));
    assertFalse(SchedulePreferences.isSupportedLocaleMode(null));
  }
}
