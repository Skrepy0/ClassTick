package com.skrepy.classtick.ui.home;

import androidx.annotation.Nullable;
import com.skrepy.classtick.data.home.ScheduleEntry;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public abstract class TimetableHomeUiState {
  private TimetableHomeUiState() {}

  public static final class Loading extends TimetableHomeUiState {}

  public static final class NoActiveTimetable extends TimetableHomeUiState {}

  public static final class Ready extends TimetableHomeUiState {
    public final String timetableName;
    @Nullable public final String startDate;
    public final int currentWeek;
    public final int totalWeeks;
    public final List<List<ScheduleEntry>> days;

    public Ready(
        String timetableName, int currentWeek, int totalWeeks, List<List<ScheduleEntry>> days) {
      this(timetableName, null, currentWeek, totalWeeks, days);
    }

    public Ready(
        String timetableName,
        @Nullable String startDate,
        int currentWeek,
        int totalWeeks,
        List<List<ScheduleEntry>> days) {
      this.timetableName = timetableName;
      this.startDate = startDate;
      this.currentWeek = currentWeek;
      this.totalWeeks = totalWeeks;
      List<List<ScheduleEntry>> copiedDays = new ArrayList<>();
      for (List<ScheduleEntry> day : days) {
        copiedDays.add(Collections.unmodifiableList(new ArrayList<>(day)));
      }
      this.days = Collections.unmodifiableList(copiedDays);
    }
  }

  public static final class EmptyWeek extends TimetableHomeUiState {
    public final String timetableName;
    @Nullable public final String startDate;
    public final int currentWeek;
    public final int totalWeeks;

    public EmptyWeek(String timetableName, int currentWeek, int totalWeeks) {
      this(timetableName, null, currentWeek, totalWeeks);
    }

    public EmptyWeek(
        String timetableName, @Nullable String startDate, int currentWeek, int totalWeeks) {
      this.timetableName = timetableName;
      this.startDate = startDate;
      this.currentWeek = currentWeek;
      this.totalWeeks = totalWeeks;
    }
  }

  public static final class Error extends TimetableHomeUiState {
    public final String message;
    public final boolean canRetry;

    public Error(@Nullable String message, boolean canRetry) {
      this.message = message == null ? "" : message;
      this.canRetry = canRetry;
    }
  }
}
