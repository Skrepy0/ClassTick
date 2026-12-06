package com.skrepy.classtick.ui.settings;

import com.skrepy.classtick.data.local.BuiltInPeriodDefinitions;
import com.skrepy.classtick.data.local.TimetablePresetPeriodEntity;
import com.skrepy.classtick.data.settings.TimetablePresetRepository;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

final class TimetablePresetEditorController {
  private TimetablePresetEditorController() {}

  static State fromPeriods(List<TimetablePresetPeriodEntity> source, boolean builtIn) {
    List<PeriodState> periods = new ArrayList<>();
    if (source != null) {
      for (int index = 0; index < source.size(); index++) {
        TimetablePresetPeriodEntity period = source.get(index);
        if (period != null) {
          periods.add(new PeriodState(index + 1, period.number, period.startTime, period.endTime));
        }
      }
    }
    return new State(periods, builtIn);
  }

  static BaseState baseState(String name, int totalWeeks, boolean builtIn) {
    return new BaseState(name, totalWeeks, builtIn);
  }

  static List<TimetablePresetRepository.PeriodDraft> defaultPeriodDrafts() {
    List<TimetablePresetRepository.PeriodDraft> periods = new ArrayList<>();
    for (int number = 1; number <= BuiltInPeriodDefinitions.PERIOD_TIMES.size(); number++) {
      String[] range = defaultPeriodRange(number);
      periods.add(new TimetablePresetRepository.PeriodDraft(number, range[0], range[1]));
    }
    return Collections.unmodifiableList(periods);
  }

  static FixedDurationState inferFixedDuration(List<TimetablePresetPeriodEntity> periods) {
    if (periods == null || periods.isEmpty()) return new FixedDurationState(false, 45);
    int common = -1;
    for (TimetablePresetPeriodEntity period : periods) {
      if (period == null) return new FixedDurationState(false, 45);
      int start = clockMinutes(period.startTime);
      int end = clockMinutes(period.endTime);
      int duration = end - start;
      if (start < 0 || end < 0 || duration <= 0) return new FixedDurationState(false, 45);
      if (common < 0) common = duration;
      else if (common != duration) return new FixedDurationState(false, common);
    }
    return new FixedDurationState(true, common);
  }

  static String updateFixedEnd(String startTime, int durationMinutes) {
    int start = clockMinutes(startTime);
    if (start < 0 || durationMinutes <= 0 || durationMinutes > 23 * 60 + 59 - start) {
      return null;
    }
    return clock(start + durationMinutes);
  }

  private static String[] defaultPeriodRange(int number) {
    if (number <= 0) return null;
    if (number <= BuiltInPeriodDefinitions.PERIOD_TIMES.size()) {
      return BuiltInPeriodDefinitions.PERIOD_TIMES.get(number - 1).split("–", -1);
    }
    String[] previous = defaultPeriodRange(number - 1);
    if (previous == null) return null;
    int previousEnd = clockMinutes(previous[1]);
    int start = previousEnd < 0 ? -1 : previousEnd + 10;
    int end = start < 0 ? -1 : start + 45;
    if (end > 23 * 60 + 59) return null;
    return new String[] {clock(start), clock(end)};
  }

  private static int clockMinutes(String value) {
    if (value == null || !value.matches("(?:[01]\\d|2[0-3]):[0-5]\\d")) return -1;
    return Integer.parseInt(value.substring(0, 2)) * 60 + Integer.parseInt(value.substring(3, 5));
  }

  private static String clock(int minutes) {
    return String.format(java.util.Locale.ROOT, "%02d:%02d", minutes / 60, minutes % 60);
  }

  static final class FixedDurationState {
    final boolean enabled;
    final int minutes;

    FixedDurationState(boolean enabled, int minutes) {
      this.enabled = enabled;
      this.minutes = minutes;
    }
  }

  static final class BaseState {
    final String name;
    final int totalWeeks;
    final boolean nameEditable;

    BaseState(String name, int totalWeeks, boolean builtIn) {
      this.name = name;
      this.totalWeeks = totalWeeks;
      this.nameEditable = !builtIn;
    }

    String saveName() {
      return nameEditable ? name : "默认";
    }
  }

  static final class State {
    private final List<PeriodState> periods;
    final boolean builtIn;

    State(List<PeriodState> periods, boolean builtIn) {
      this.periods = periods;
      this.builtIn = builtIn;
    }

    List<PeriodState> periods() {
      return Collections.unmodifiableList(periods);
    }

    PeriodState addPeriod() {
      int number = periods.size() + 1;
      String[] range = defaultPeriodRange(number);
      if (range == null) return null;
      PeriodState state = new PeriodState(number, 0, range[0], range[1]);
      periods.add(state);
      return state;
    }

    boolean removePeriod(int index) {
      if (periods.size() <= 1 || index < 0 || index >= periods.size()) return false;
      periods.remove(index);
      for (int position = 0; position < periods.size(); position++) {
        periods.get(position).number = position + 1;
      }
      return true;
    }

    List<TimetablePresetRepository.PeriodDraft> toDrafts() {
      List<TimetablePresetRepository.PeriodDraft> drafts = new ArrayList<>(periods.size());
      for (PeriodState period : periods) drafts.add(period.toDraft());
      return drafts;
    }
  }

  static final class PeriodState {
    int number;
    final int originalNumber;
    String startTime;
    String endTime;

    PeriodState(int number, int originalNumber, String startTime, String endTime) {
      this.number = number;
      this.originalNumber = originalNumber;
      this.startTime = startTime;
      this.endTime = endTime;
    }

    TimetablePresetRepository.PeriodDraft toDraft() {
      return new TimetablePresetRepository.PeriodDraft(number, originalNumber, startTime, endTime);
    }
  }
}
