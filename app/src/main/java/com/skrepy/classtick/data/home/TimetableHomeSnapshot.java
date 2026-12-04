package com.skrepy.classtick.data.home;

import androidx.annotation.Nullable;
import com.skrepy.classtick.data.local.TimetableEntity;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class TimetableHomeSnapshot {
  @Nullable public final TimetableEntity timetable;
  public final int weekNumber;
  public final List<ScheduleEntry> entries;
  public final boolean replacedPreferredTimetable;

  public TimetableHomeSnapshot(
      @Nullable TimetableEntity timetable,
      int weekNumber,
      List<ScheduleEntry> entries,
      boolean replacedPreferredTimetable) {
    this.timetable = timetable;
    this.weekNumber = weekNumber;
    this.entries = Collections.unmodifiableList(new ArrayList<>(entries));
    this.replacedPreferredTimetable = replacedPreferredTimetable;
  }
}
