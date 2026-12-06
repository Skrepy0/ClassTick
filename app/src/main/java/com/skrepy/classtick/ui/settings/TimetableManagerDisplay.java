package com.skrepy.classtick.ui.settings;

import java.util.List;

final class TimetableManagerDisplay {
  private TimetableManagerDisplay() {}

  static int meetingCount(boolean isNewCourse, List<?> meetings) {
    if (isNewCourse) return 1;
    return meetings == null ? 0 : meetings.size();
  }

  static boolean shouldReloadOnResume(String page) {
    return TimetableManagerActivity.PAGE_LIST.equals(page)
        || TimetableManagerActivity.PAGE_COURSES.equals(page)
        || TimetableManagerActivity.PAGE_COURSE.equals(page);
  }

  static boolean isActionEnabled(boolean savingChanges) {
    return !savingChanges;
  }

  static boolean shouldSaveCourseBeforeOpeningMeetings(boolean isNewCourse, boolean isDirty) {
    return isNewCourse || isDirty;
  }
}
