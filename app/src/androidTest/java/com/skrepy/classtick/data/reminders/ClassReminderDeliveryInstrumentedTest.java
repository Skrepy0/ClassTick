package com.skrepy.classtick.data.reminders;

import static org.junit.Assert.assertEquals;

import android.app.NotificationManager;
import android.content.Context;
import android.content.ContextWrapper;
import android.content.Intent;
import android.content.SharedPreferences;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import java.io.File;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AndroidJUnit4.class)
public class ClassReminderDeliveryInstrumentedTest {
  @Test
  public void deliveryCompletesSynchronouslyWithoutOpeningScheduleStorage() {
    Context application = ApplicationProvider.getApplicationContext();
    AtomicInteger storageRequests = new AtomicInteger();
    Context deliveryContext =
        new ContextWrapper(application) {
          @Override
          public Context getApplicationContext() {
            return this;
          }

          @Override
          public SharedPreferences getSharedPreferences(String name, int mode) {
            storageRequests.incrementAndGet();
            return super.getSharedPreferences(name, mode);
          }

          @Override
          public File getDatabasePath(String name) {
            storageRequests.incrementAndGet();
            return super.getDatabasePath(name);
          }
        };
    String identity = "class-reminder:991:992:993:2099-12-07";
    ReminderNotification.Payload payload =
        new ReminderNotification.Payload(
            identity, 993, "Reminder delivery test", "2099-12-07T08:00", null, null);
    Intent intent =
        ClassReminderCoordinator.alarmIntent(deliveryContext, identity)
            .putExtra(ReminderNotification.EXTRA_IDENTITY_KEY, identity)
            .putExtra(ReminderNotification.EXTRA_REQUEST_CODE, payload.requestCode)
            .putExtra(ReminderNotification.EXTRA_COURSE_NAME, payload.courseName)
            .putExtra(ReminderNotification.EXTRA_CLASS_START, payload.classStart);
    try {
      // No pending asynchronous broadcast result is supplied: the payload must be sufficient
      // to finish delivery here, without starting a schedule reload.
      new ClassReminderReceiver().onReceive(deliveryContext, intent);
      assertEquals(0, storageRequests.get());
    } finally {
      NotificationManager notifications = application.getSystemService(NotificationManager.class);
      if (notifications != null) notifications.cancel(ReminderNotification.notificationId(payload));
    }
  }
}
