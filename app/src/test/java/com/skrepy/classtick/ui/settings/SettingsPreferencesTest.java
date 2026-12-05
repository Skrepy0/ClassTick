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

  @Test
  public void generalSettingsUseDistinctLanguageAndInterfaceSections() {
    assertTrue(SettingsActivity.SECTION_LANGUAGE.equals("language"));
    assertTrue(SettingsActivity.SECTION_INTERFACE.equals("interface"));
    assertFalse(SettingsActivity.SECTION_LANGUAGE.equals(SettingsActivity.SECTION_INTERFACE));
  }

  @Test
  public void localeSummaryMapsEachSupportedMode() {
    assertTrue(
        SettingsActivity.localeSummaryResource(SchedulePreferences.LOCALE_SYSTEM)
            == com.skrepy.classtick.R.string.settings_language_system);
    assertTrue(
        SettingsActivity.localeSummaryResource(SchedulePreferences.LOCALE_ZH_CN)
            == com.skrepy.classtick.R.string.settings_language_zh);
    assertTrue(
        SettingsActivity.localeSummaryResource(SchedulePreferences.LOCALE_EN)
            == com.skrepy.classtick.R.string.settings_language_en);
  }
}
