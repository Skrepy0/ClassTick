package com.skrepy.classtick.ui.settings;

import java.util.Arrays;

final class TimetableWeekSelection {
  private TimetableWeekSelection() {}

  enum Preset {
    NONE,
    ODD,
    EVEN,
    ALL
  }

  static State forPreset(Preset preset, int totalWeeks) {
    boolean[] selected = new boolean[Math.max(0, totalWeeks) + 1];
    for (int week = 1; week <= totalWeeks; week++) {
      selected[week] =
          preset == Preset.ALL
              || (preset == Preset.ODD && (week & 1) == 1)
              || (preset == Preset.EVEN && (week & 1) == 0);
    }
    return new State(preset, selected);
  }

  static final class State {
    private final Preset preset;
    private final boolean[] selected;

    State(Preset preset, boolean[] selected) {
      this.preset = preset;
      this.selected = Arrays.copyOf(selected, selected.length);
    }

    State toggleManual(int week) {
      boolean[] next = Arrays.copyOf(selected, selected.length);
      if (week > 0 && week < next.length) {
        next[week] = !next[week];
      }
      return new State(Preset.NONE, next);
    }

    boolean presetSelected() {
      return preset != Preset.NONE;
    }

    boolean isWeekSelected(int week) {
      return week > 0 && week < selected.length && selected[week];
    }
  }
}
