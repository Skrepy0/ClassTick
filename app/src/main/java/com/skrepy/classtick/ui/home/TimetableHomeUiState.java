package com.skrepy.classtick.ui.home;

import androidx.annotation.Nullable;
import com.skrepy.classtick.data.home.ScheduleEntry;
import com.skrepy.classtick.data.local.TimetablePresetPeriodEntity;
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
    public final List<TimetablePresetPeriodEntity> presetPeriods;

    public Ready(
        String timetableName, int currentWeek, int totalWeeks, List<List<ScheduleEntry>> days) {
      this(timetableName, null, currentWeek, totalWeeks, days, Collections.emptyList());
    }

    public Ready(
        String timetableName,
        @Nullable String startDate,
        int currentWeek,
        int totalWeeks,
        List<List<ScheduleEntry>> days) {
      this(timetableName, startDate, currentWeek, totalWeeks, days, Collections.emptyList());
    }

    public Ready(
        String timetableName,
        @Nullable String startDate,
        int currentWeek,
        int totalWeeks,
        List<List<ScheduleEntry>> days,
        List<TimetablePresetPeriodEntity> presetPeriods) {
      this.timetableName = timetableName;
      this.startDate = startDate;
      this.currentWeek = currentWeek;
      this.totalWeeks = totalWeeks;
      List<List<ScheduleEntry>> copiedDays = new ArrayList<>();
      for (List<ScheduleEntry> day : days)
        copiedDays.add(Collections.unmodifiableList(new ArrayList<>(day)));
      this.days = Collections.unmodifiableList(copiedDays);
      this.presetPeriods = Collections.unmodifiableList(new ArrayList<>(presetPeriods));
    }
  }

  public static final class EmptyWeek extends TimetableHomeUiState {
    public final String timetableName;
    @Nullable public final String startDate;
    public final int currentWeek;
    public final int totalWeeks;
    public final List<TimetablePresetPeriodEntity> presetPeriods;

    public EmptyWeek(String timetableName, int currentWeek, int totalWeeks) {
      this(timetableName, null, currentWeek, totalWeeks, Collections.emptyList());
    }

    public EmptyWeek(
        String timetableName, @Nullable String startDate, int currentWeek, int totalWeeks) {
      this(timetableName, startDate, currentWeek, totalWeeks, Collections.emptyList());
    }

    public EmptyWeek(
        String timetableName,
        @Nullable String startDate,
        int currentWeek,
        int totalWeeks,
        List<TimetablePresetPeriodEntity> presetPeriods) {
      this.timetableName = timetableName;
      this.startDate = startDate;
      this.currentWeek = currentWeek;
      this.totalWeeks = totalWeeks;
      this.presetPeriods = Collections.unmodifiableList(new ArrayList<>(presetPeriods));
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
