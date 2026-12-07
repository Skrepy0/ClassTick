package com.skrepy.classtick.data.reminders;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.time.LocalDateTime;
import org.junit.Test;

public class ReminderNotificationTest {
  @Test
  public void payloadContainsCourseAndStartTime() {
    String content =
        ReminderNotification.formatContent(
            "Math", LocalDateTime.of(2026, 12, 9, 9, 0), "Room 1", "Teacher");

    assertTrue(content.contains("Math"));
    assertTrue(content.contains("12/9 09:00"));
  }

  @Test
  public void payloadIncludesOptionalLocationAndTeacher() {
    String content =
        ReminderNotification.formatContent(
            "Math", LocalDateTime.of(2026, 12, 9, 9, 0), "Room 1", "Teacher");

    assertTrue(content.contains("Room 1"));
    assertTrue(content.contains("Teacher"));
  }

  @Test
  public void payloadOmitsMissingOptionalFields() {
    assertEquals(
        "Math · 12/9 09:00",
        ReminderNotification.formatContent("Math", LocalDateTime.of(2026, 12, 9, 9, 0), " ", null));
  }

  @Test
  public void notificationIdUsesIdentityInsteadOfCollidingRequestCode() {
    ReminderNotification.Payload first =
        new ReminderNotification.Payload(
            "class-reminder:1:2:34:2026-12-09", 123, "Math", "2026-12-09T09:00", null, null);
    ReminderNotification.Payload second =
        new ReminderNotification.Payload(
            "class-reminder:1:3:3:2026-12-09", 123, "Physics", "2026-12-09T09:00", null, null);

    assertEquals(123, first.requestCode);
    assertEquals(123, second.requestCode);
    org.junit.Assert.assertNotEquals(
        ReminderNotification.notificationId(first), ReminderNotification.notificationId(second));
  }
}
