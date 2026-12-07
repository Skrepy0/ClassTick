package com.skrepy.classtick.data.preferences;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertSame;

import java.util.concurrent.atomic.AtomicReference;
import org.junit.Test;

public class SchedulePreferencesStoreTest {
  @Test
  public void reminderMinutesAreClampedWithoutRounding() {
    assertEquals(0, SchedulePreferences.normalizeClassReminderMinutes(-1));
    assertEquals(1, SchedulePreferences.normalizeClassReminderMinutes(1));
    assertEquals(2, SchedulePreferences.normalizeClassReminderMinutes(2));
    assertEquals(7, SchedulePreferences.normalizeClassReminderMinutes(7));
    assertEquals(120, SchedulePreferences.normalizeClassReminderMinutes(121));
  }

  @Test
  public void reminderMinutesDefaultToZero() {
    assertEquals(0, SchedulePreferences.DEFAULT_CLASS_REMINDER_MINUTES);
    assertEquals(0, SchedulePreferences.normalizeClassReminderMinutes(0));
  }

  @Test
  public void writeFailureIsReportedToListener() {
    SchedulePreferencesStore store = new SchedulePreferencesStore();
    AtomicReference<Throwable> reported = new AtomicReference<>();
    store.setWriteErrorListener(reported::set);
    IllegalStateException failure = new IllegalStateException("write failed");

    store.reportWriteFailure(failure);

    assertSame(failure, reported.get());
  }
}
