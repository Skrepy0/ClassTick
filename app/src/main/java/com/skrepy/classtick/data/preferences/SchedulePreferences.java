package com.skrepy.classtick.data.preferences;

import androidx.datastore.preferences.core.Preferences;
import androidx.datastore.preferences.core.PreferencesKeys;

public final class SchedulePreferences {
  public static final Preferences.Key<Long> ACTIVE_TIMETABLE_ID =
      PreferencesKeys.longKey("active_timetable_id");
  public static final Preferences.Key<String> LOCALE_MODE =
      PreferencesKeys.stringKey("locale_mode");
  public static final Preferences.Key<String> WEEK_DISPLAY_MODE =
      PreferencesKeys.stringKey("week_display_mode");
  public static final Preferences.Key<Integer> LAST_VIEWED_WEEK =
      PreferencesKeys.intKey("last_viewed_week");
  public static final Preferences.Key<Boolean> SHOW_ALL_COURSES =
      PreferencesKeys.booleanKey("show_all_courses");
  public static final Preferences.Key<Boolean> SHOW_WEEKEND =
      PreferencesKeys.booleanKey("show_weekend");
  public static final Preferences.Key<String> COURSE_CARD_DENSITY =
      PreferencesKeys.stringKey("course_card_density");
  public static final Preferences.Key<String> THEME_MODE = PreferencesKeys.stringKey("theme_mode");
  public static final Preferences.Key<String> THEME_COLOR =
      PreferencesKeys.stringKey("theme_color");
  public static final Preferences.Key<String> TIMETABLE_BACKGROUND_URI =
      PreferencesKeys.stringKey("timetable_background_uri");
  public static final Preferences.Key<Integer> TIMETABLE_BACKGROUND_BLUR =
      PreferencesKeys.intKey("timetable_background_blur");
  public static final Preferences.Key<Integer> TIMETABLE_BACKGROUND_OPACITY =
      PreferencesKeys.intKey("timetable_background_opacity");
  public static final Preferences.Key<Boolean> SHOW_PERIOD_TIMES =
      PreferencesKeys.booleanKey("show_period_times");
  public static final Preferences.Key<Boolean> SHOW_DAY_NUMBERS =
      PreferencesKeys.booleanKey("show_day_numbers");
  public static final Preferences.Key<Boolean> SHOW_COURSE_CATEGORY =
      PreferencesKeys.booleanKey("show_course_category");
  public static final Preferences.Key<Integer> RECYCLE_BIN_RETENTION_DAYS =
      PreferencesKeys.intKey("recycle_bin_retention_days");
  public static final Preferences.Key<Integer> CLASS_REMINDER_MINUTES =
      PreferencesKeys.intKey("class_reminder_minutes");

  public static final int DEFAULT_RECYCLE_BIN_RETENTION_DAYS = 30;
  public static final int DEFAULT_CLASS_REMINDER_MINUTES = 0;
  public static final int MIN_CLASS_REMINDER_MINUTES = 0;
  public static final int MAX_CLASS_REMINDER_MINUTES = 120;
  public static final int CLASS_REMINDER_MINUTE_STEP = 5;

  public static int normalizeClassReminderMinutes(int minutes) {
    int clamped =
        Math.max(MIN_CLASS_REMINDER_MINUTES, Math.min(MAX_CLASS_REMINDER_MINUTES, minutes));
    return clamped - clamped % CLASS_REMINDER_MINUTE_STEP;
  }

  public static final String LOCALE_SYSTEM = "SYSTEM";
  public static final String LOCALE_ZH_CN = "ZH_CN";
  public static final String LOCALE_EN = "EN";

  public static boolean isSupportedLocaleMode(String mode) {
    return LOCALE_SYSTEM.equals(mode) || LOCALE_ZH_CN.equals(mode) || LOCALE_EN.equals(mode);
  }

  private SchedulePreferences() {}
}
