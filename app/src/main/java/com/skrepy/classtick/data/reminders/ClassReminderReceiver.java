package com.skrepy.classtick.data.reminders;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.util.Log;
import androidx.annotation.Nullable;

public final class ClassReminderReceiver extends BroadcastReceiver {
  static final String ACTION_REMIND_LEGACY = "com.skrepy.classtick.SHOW_CLASS_REMINDER";
  public static final String ACTION_REMIND = "com.skrepy.classtick.SHOW_CLASS_REMINDER_FOREGROUND";
  static final String EXTRA_TRIGGER_AT_MILLIS = "class_reminder_trigger_at_millis";
  static final String EXTRA_REGISTERED_AT_MILLIS = "class_reminder_registered_at_millis";

  /**
   * @deprecated Boot and time-change events are handled by ClassReminderBootReceiver.
   */
  @Deprecated public static final String ACTION_BOOT_COMPLETED = Intent.ACTION_BOOT_COMPLETED;

  private static final String TAG = "ClassReminderReceiver";

  @Override
  public void onReceive(Context context, @Nullable Intent intent) {
    if (context == null || intent == null) return;
    String action = intent.getAction();
    if (!ACTION_REMIND.equals(action) && !ACTION_REMIND_LEGACY.equals(action)) return;
    long receivedAt = System.currentTimeMillis();
    long triggerAt = intent.getLongExtra(EXTRA_TRIGGER_AT_MILLIS, -1L);
    Log.i(
        TAG,
        "Alarm broadcast received: identity="
            + intent.getStringExtra(ReminderNotification.EXTRA_IDENTITY_KEY)
            + ", pid="
            + android.os.Process.myPid()
            + ", registeredAtMillis="
            + intent.getLongExtra(EXTRA_REGISTERED_AT_MILLIS, -1L)
            + ", triggerAtMillis="
            + triggerAt
            + ", receivedAtMillis="
            + receivedAt
            + ", delayMillis="
            + (triggerAt < 0 ? "unknown" : String.valueOf(receivedAt - triggerAt))
            + ", action="
            + action
            + ", flags=0x"
            + Integer.toHexString(intent.getFlags())
            + ", backgroundRestricted="
            + ClassReminderAccess.isBackgroundRestricted(context)
            + ", batteryExempt="
            + ClassReminderAccess.isBatteryExempt(context));
    String courseName = intent.getStringExtra(ReminderNotification.EXTRA_COURSE_NAME);
    String classStart = intent.getStringExtra(ReminderNotification.EXTRA_CLASS_START);
    if (courseName == null || courseName.trim().isEmpty() || classStart == null) {
      Log.w(TAG, "Ignoring class reminder without course payload");
      return;
    }
    Log.i(
        TAG,
        "Received class reminder for "
            + courseName
            + " at "
            + classStart
            + " ("
            + intent.getStringExtra(ReminderNotification.EXTRA_IDENTITY_KEY)
            + "), action="
            + action
            + ", foregroundDelivery="
            + ((intent.getFlags() & Intent.FLAG_RECEIVER_FOREGROUND) != 0));
    ReminderNotification.post(
        context,
        new ReminderNotification.Payload(
            intent.getStringExtra(ReminderNotification.EXTRA_IDENTITY_KEY),
            intent.getIntExtra(ReminderNotification.EXTRA_REQUEST_CODE, 0),
            courseName,
            classStart,
            intent.getStringExtra(ReminderNotification.EXTRA_TEACHER),
            intent.getStringExtra(ReminderNotification.EXTRA_LOCATION)));

    // All future course alarms are already registered. Delivery only needs the payload;
    // do not open the database or rebuild the remaining alarms on every notification.
    // Boot/time changes and edits made through the UI trigger their own rescheduling.
  }
}
