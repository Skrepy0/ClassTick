package com.skrepy.classtick.ui.settings;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.skrepy.classtick.data.local.TimetablePresetPeriodEntity;
import com.skrepy.classtick.data.settings.TimetablePresetRepository;
import java.util.Arrays;
import org.junit.Test;

public class TimetablePresetEditorControllerTest {
  @Test
  public void snapshotStateKeepsOriginalNumbersWhenRowsAreRenumbered() {
    TimetablePresetEditorController.State state =
        TimetablePresetEditorController.fromPeriods(
            Arrays.asList(period(2, "08:50", "09:35"), period(4, "10:00", "10:45")), false);

    state.removePeriod(0);
    TimetablePresetRepository.PeriodDraft draft = state.periods().get(0).toDraft();

    assertEquals(1, draft.number);
    assertEquals(4, draft.originalNumber);
    assertEquals("10:00", draft.startTime);
    assertEquals("10:45", draft.endTime);
  }

  @Test
  public void addingPeriodUsesReferenceScheduleUntilItRunsOut() {
    TimetablePresetEditorController.State state =
        TimetablePresetEditorController.fromPeriods(
            Arrays.asList(period(1, "08:00", "08:45")), false);

    TimetablePresetEditorController.PeriodState added = state.addPeriod();

    assertEquals(2, added.number);
    assertEquals(0, added.originalNumber);
    assertEquals("08:55", added.startTime);
    assertEquals("09:40", added.endTime);
  }

  @Test
  public void builtInBaseStateAlwaysUsesDefaultDisplayName() {
    TimetablePresetEditorController.BaseState base =
        TimetablePresetEditorController.baseState("Renamed", 16, true);

    assertEquals("默认", base.saveName());
    assertFalse(base.nameEditable);
  }

  @Test
  public void fixedDurationRulesRemainPure() {
    TimetablePresetEditorController.FixedDurationState equal =
        TimetablePresetEditorController.inferFixedDuration(
            Arrays.asList(period(1, "08:00", "08:45"), period(2, "08:50", "09:35")));
    TimetablePresetEditorController.FixedDurationState mixed =
        TimetablePresetEditorController.inferFixedDuration(
            Arrays.asList(period(1, "08:00", "08:45"), period(2, "08:50", "09:40")));

    assertTrue(equal.enabled);
    assertEquals(45, equal.minutes);
    assertFalse(mixed.enabled);
    assertEquals("09:15", TimetablePresetEditorController.updateFixedEnd("08:30", 45));
    assertNull(TimetablePresetEditorController.updateFixedEnd("23:30", 45));
  }

  private static TimetablePresetPeriodEntity period(int number, String start, String end) {
    return new TimetablePresetPeriodEntity(0L, 1L, number, start, end);
  }
}
