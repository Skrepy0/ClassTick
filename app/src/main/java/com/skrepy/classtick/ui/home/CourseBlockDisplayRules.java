package com.skrepy.classtick.ui.home;

import androidx.annotation.Nullable;

public final class CourseBlockDisplayRules {
  private static final String CLOCK_RANGE_MODE = "CLOCK_RANGE";

  private CourseBlockDisplayRules() {}

  public static String formatLocation(@Nullable String location) {
    if (location == null || location.trim().isEmpty()) {
      return "";
    }
    return "@" + location.trim();
  }

  @Nullable
  public static String formatTime(
      @Nullable String timeMode,
      @Nullable String periodLabel,
      @Nullable String displayTime,
      @Nullable String startTime,
      @Nullable String endTime) {
    if (!CLOCK_RANGE_MODE.equals(timeMode)) {
      return null;
    }
    if (displayTime != null && !displayTime.trim().isEmpty()) {
      return displayTime.trim();
    }
    if (startTime != null
        && !startTime.trim().isEmpty()
        && endTime != null
        && !endTime.trim().isEmpty()) {
      return startTime.trim() + "–" + endTime.trim();
    }
    return null;
  }
}
