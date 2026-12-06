package com.skrepy.classtick.ui.settings;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class TimetableWeekSelectionTest {
  @Test
  public void manualToggleChangesWeekOnFirstTapAfterPreset() {
    TimetableWeekSelection.State state =
        TimetableWeekSelection.forPreset(TimetableWeekSelection.Preset.ODD, 8);

    TimetableWeekSelection.State changed = state.toggleManual(2);

    assertFalse(changed.presetSelected());
    assertTrue(changed.isWeekSelected(2));
    assertTrue(changed.isWeekSelected(1));
  }
}
