package com.skrepy.classtick.ui.settings;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import org.junit.Test;

public class MeetingEditorControllerTest {
  @Test
  public void parsesAndFormatsWeekRangesWithoutDuplicates() {
    List<Integer> weeks = MeetingEditorController.parseWeeks("1-3, 3, 5", 16);

    assertEquals(Arrays.asList(1, 2, 3, 5), weeks);
    assertEquals("1-3,5", MeetingEditorController.formatWeeks(new LinkedHashSet<>(weeks)));
  }

  @Test(expected = IllegalArgumentException.class)
  public void rejectsWeeksOutsideTimetable() {
    MeetingEditorController.parseWeeks("1-17", 16);
  }

  @Test
  public void validPeriodMeetingCanBeSavedAndPreservesEntityValidation() {
    RecordingCallbacks callbacks = new RecordingCallbacks();
    MeetingEditorController controller =
        new MeetingEditorController(
            Collections.singletonList(
                MeetingDraft.periods(2, 1, 2, Arrays.asList(1, 2), "Teacher", "Room", "")),
            16,
            callbacks);

    controller.save();

    assertTrue(callbacks.saved);
    assertFalse(callbacks.validationFailed);
    assertTrue(callbacks.drafts.get(0).toEntity(7L).hasValidSchedule());
  }

  @Test
  public void invalidClockMeetingIsRejectedBeforeSave() {
    RecordingCallbacks callbacks = new RecordingCallbacks();
    MeetingEditorController controller =
        new MeetingEditorController(
            Collections.singletonList(
                MeetingDraft.clock(2, "11:00", "10:00", Arrays.asList(1), null, null, null)),
            16,
            callbacks);

    controller.save();

    assertFalse(callbacks.saved);
    assertTrue(callbacks.validationFailed);
  }

  private static final class RecordingCallbacks implements MeetingEditorCallbacks {
    boolean saved;
    boolean validationFailed;
    List<MeetingDraft> drafts;

    @Override
    public void onSave(List<MeetingDraft> drafts) {
      saved = true;
      this.drafts = drafts;
    }

    @Override
    public void onValidationError(String message) {
      validationFailed = true;
    }
  }
}
