package com.skrepy.classtick.data.home;

import androidx.annotation.Nullable;
import com.skrepy.classtick.data.local.TimetableEntity;
import com.skrepy.classtick.data.local.TimetablePresetPeriodEntity;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class TimetableHomeSnapshot {
  @Nullable public final TimetableEntity timetable;
  public final int weekNumber;
  public final List<ScheduleEntry> entries;
  public final List<TimetablePresetPeriodEntity> presetPeriods;
  public final boolean replacedPreferredTimetable;

  public TimetableHomeSnapshot(
      @Nullable TimetableEntity timetable,
      int weekNumber,
      List<ScheduleEntry> entries,
      boolean replacedPreferredTimetable) {
    this(timetable, weekNumber, entries, Collections.emptyList(), replacedPreferredTimetable);
  }

  public TimetableHomeSnapshot(
      @Nullable TimetableEntity timetable,
      int weekNumber,
      List<ScheduleEntry> entries,
      List<TimetablePresetPeriodEntity> presetPeriods,
      boolean replacedPreferredTimetable) {
    this.timetable = timetable;
    this.weekNumber = weekNumber;
    this.entries = Collections.unmodifiableList(new ArrayList<>(entries));
    this.presetPeriods = Collections.unmodifiableList(new ArrayList<>(presetPeriods));
    this.replacedPreferredTimetable = replacedPreferredTimetable;
  }
}
