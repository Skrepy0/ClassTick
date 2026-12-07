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
}
