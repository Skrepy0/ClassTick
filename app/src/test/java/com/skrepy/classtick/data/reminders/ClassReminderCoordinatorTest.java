package com.skrepy.classtick.data.reminders;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;

import java.time.LocalDate;
import org.junit.Test;

public class ClassReminderCoordinatorTest {
  @Test
  public void pendingIntentDataRetainsFullIdentityKey() {
    String identityKey =
        ClassReminderScheduler.identityKey(11L, 22L, 33L, LocalDate.of(2026, 12, 9));

    assertEquals(identityKey, ClassReminderCoordinator.pendingIntentData(identityKey));
  }

  @Test
  public void pendingIntentDataSeparatesRequestCodeCollisions() {
    LocalDate date = LocalDate.of(2026, 12, 9);
    String first = ClassReminderScheduler.identityKey(1L, 2L, 34L, date);
    String second = ClassReminderScheduler.identityKey(1L, 3L, 3L, date);

    assertEquals(
        ClassReminderScheduler.requestCode(1L, 2L, 34L, date),
        ClassReminderScheduler.requestCode(1L, 3L, 3L, date));
    assertNotEquals(first, second);
    assertNotEquals(
        ClassReminderCoordinator.pendingIntentData(first),
        ClassReminderCoordinator.pendingIntentData(second));
  }
}
