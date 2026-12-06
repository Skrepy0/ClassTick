package com.skrepy.classtick.ui.settings;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class CourseEditorControllerTest {
  @Test
  public void dirtyExistingCourseSavesBeforeOpeningMeetings() {
    RecordingCallbacks callbacks = new RecordingCallbacks();
    CourseEditorController controller =
        new CourseEditorController(new CourseDraft(42L, "Math", true), callbacks);

    controller.openMeetings();

    assertTrue(callbacks.saveRequested);
    assertTrue(callbacks.openMeetingsAfterSave);
    assertFalse(callbacks.directOpen);
  }

  @Test
  public void cleanExistingCourseOpensMeetingsDirectly() {
    RecordingCallbacks callbacks = new RecordingCallbacks();
    CourseEditorController controller =
        new CourseEditorController(new CourseDraft(42L, "Math", false), callbacks);

    controller.openMeetings();

    assertFalse(callbacks.saveRequested);
    assertTrue(callbacks.directOpen);
  }

  @Test
  public void newCourseSavesBeforeOpeningMeetings() {
    RecordingCallbacks callbacks = new RecordingCallbacks();
    CourseEditorController controller =
        new CourseEditorController(new CourseDraft(0L, "Math", false), callbacks);

    controller.openMeetings();

    assertTrue(callbacks.saveRequested);
    assertTrue(callbacks.openMeetingsAfterSave);
    assertFalse(callbacks.directOpen);
  }

  private static final class RecordingCallbacks implements CourseEditorCallbacks {
    boolean saveRequested;
    boolean openMeetingsAfterSave;
    boolean directOpen;

    @Override
    public void onSaveRequested(CourseDraft draft, boolean openMeetingsAfterSave) {
      saveRequested = true;
      this.openMeetingsAfterSave = openMeetingsAfterSave;
    }

    @Override
    public void onOpenMeetings(CourseDraft draft) {
      directOpen = true;
    }
  }
}
