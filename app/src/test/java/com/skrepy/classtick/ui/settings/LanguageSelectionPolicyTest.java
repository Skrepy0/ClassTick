package com.skrepy.classtick.ui.settings;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class LanguageSelectionPolicyTest {
  @Test
  public void bindingSelectionDoesNotApplyLocale() {
    assertFalse(SettingsDetailActivity.shouldApplyLanguageSelection("zh", "en", true));
  }

  @Test
  public void selectingCurrentLocaleDoesNotApplyLocale() {
    assertFalse(SettingsDetailActivity.shouldApplyLanguageSelection("zh", "zh", false));
  }

  @Test
  public void selectingDifferentLocaleAppliesLocale() {
    assertTrue(SettingsDetailActivity.shouldApplyLanguageSelection("zh", "en", false));
  }
}
