package com.skrepy.classtick.data.reminders;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.util.Log;
import androidx.annotation.Nullable;

public final class ClassReminderReceiver extends BroadcastReceiver {
  public static final String ACTION_REMIND = "com.skrepy.classtick.SHOW_CLASS_REMINDER";
  public static final String ACTION_BOOT_COMPLETED = Intent.ACTION_BOOT_COMPLETED;

  private static final String TAG = "ClassReminderReceiver";

  @Override
  public void onReceive(Context context, @Nullable Intent intent) {
    if (context == null || intent == null) return;
    String action = intent.getAction();
    if (ACTION_BOOT_COMPLETED.equals(action)) {
      PendingResult pendingResult = goAsync();
      ClassReminderCoordinator.reschedule(context, pendingResult::finish);
      return;
    }
    if (!ACTION_REMIND.equals(action)) return;
    String courseName = intent.getStringExtra(ReminderNotification.EXTRA_COURSE_NAME);
    String classStart = intent.getStringExtra(ReminderNotification.EXTRA_CLASS_START);
    if (courseName == null || courseName.trim().isEmpty() || classStart == null) {
      Log.w(TAG, "Ignoring class reminder without course payload");
      return;
    }
    ReminderNotification.post(
        context,
        new ReminderNotification.Payload(
            intent.getStringExtra(ReminderNotification.EXTRA_IDENTITY_KEY),
            intent.getIntExtra(ReminderNotification.EXTRA_REQUEST_CODE, 0),
            courseName,
            classStart,
            intent.getStringExtra(ReminderNotification.EXTRA_TEACHER),
            intent.getStringExtra(ReminderNotification.EXTRA_LOCATION)));
  }
}
