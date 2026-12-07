package com.skrepy.classtick.data.reminders;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import java.time.LocalDate;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AndroidJUnit4.class)
public class ClassReminderPendingIntentInstrumentedTest {
  @Test
  public void cancellationLookupPreservesPayloadAlreadyHeldBySystem() throws Exception {
    Context context = ApplicationProvider.getApplicationContext();
    LocalDate date = LocalDate.of(2099, 12, 7);
    String identity = ClassReminderScheduler.identityKey(991L, 992L, 993L, date);
    Intent intent =
        ClassReminderCoordinator.alarmIntent(context, identity)
            .putExtra("test_payload", "retained");
    // Omit the course payload so this test cannot post a user notification.
    PendingIntent original =
        PendingIntent.getBroadcast(
            context,
            ClassReminderScheduler.requestCode(991L, 992L, 993L, date),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    try {
      assertEquals(original, ClassReminderCoordinator.findAlarmPendingIntent(context, identity));
      CountDownLatch finished = new CountDownLatch(1);
      AtomicReference<String> payload = new AtomicReference<>();
      AtomicReference<Integer> flags = new AtomicReference<>();
      original.send(
          context,
          0,
          null,
          (pendingIntent, delivered, resultCode, resultData, resultExtras) -> {
            payload.set(delivered.getStringExtra("test_payload"));
            flags.set(delivered.getFlags());
            finished.countDown();
          },
          null);
      assertTrue(finished.await(5, TimeUnit.SECONDS));
      assertEquals("retained", payload.get());
      assertTrue((flags.get() & Intent.FLAG_RECEIVER_FOREGROUND) != 0);
    } finally {
      original.cancel();
    }
  }

  @Test
  public void cancellationLookupDoesNotCreateMissingPendingIntent() {
    Context context = ApplicationProvider.getApplicationContext();
    String identity =
        ClassReminderScheduler.identityKey(994L, 995L, 996L, LocalDate.of(2099, 12, 8));
    assertNull(ClassReminderCoordinator.findAlarmPendingIntent(context, identity));
  }
}
