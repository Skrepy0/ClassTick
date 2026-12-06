package com.skrepy.classtick.ui.settings;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.Collections;
import org.junit.Test;

public class TimetableManagerDisplayTest {
  @Test
  public void newCourseShowsItsDefaultMeeting() {
    assertEquals(1, TimetableManagerDisplay.meetingCount(true, Collections.emptyList()));
  }

  @Test
  public void existingCourseShowsPersistedMeetingCount() {
    assertEquals(2, TimetableManagerDisplay.meetingCount(false, Arrays.asList("one", "two")));
  }

  @Test
  public void pageLoadEnablesActionWhenNoSaveIsInProgress() {
    assertTrue(TimetableManagerDisplay.isActionEnabled(false));
    assertFalse(TimetableManagerDisplay.isActionEnabled(true));
  }

  @Test
  public void courseEditorRefreshesAfterMeetingEditorReturns() {
    assertTrue(TimetableManagerDisplay.shouldReloadOnResume(TimetableManagerActivity.PAGE_COURSE));
    assertFalse(
        TimetableManagerDisplay.shouldReloadOnResume(TimetableManagerActivity.PAGE_MEETINGS));
  }

  @Test
  public void dirtyExistingCourseMustSaveBeforeOpeningMeetings() {
    assertTrue(TimetableManagerDisplay.shouldSaveCourseBeforeOpeningMeetings(false, true));
    assertFalse(TimetableManagerDisplay.shouldSaveCourseBeforeOpeningMeetings(false, false));
    assertTrue(TimetableManagerDisplay.shouldSaveCourseBeforeOpeningMeetings(true, false));
  }
}
