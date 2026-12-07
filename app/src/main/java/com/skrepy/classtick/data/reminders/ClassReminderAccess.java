package com.skrepy.classtick.data.reminders;

import android.app.ActivityManager;
import android.content.Context;
import android.os.Build;
import android.os.PowerManager;

/** Background execution access is separate from notification and exact alarm access. */
public final class ClassReminderAccess {
  private ClassReminderAccess() {}

  public static boolean isBackgroundRestricted(Context context) {
    ActivityManager manager = context.getSystemService(ActivityManager.class);
    return Build.VERSION.SDK_INT >= Build.VERSION_CODES.P
        && manager != null
        && manager.isBackgroundRestricted();
  }

  public static boolean isBatteryExempt(Context context) {
    PowerManager manager = context.getSystemService(PowerManager.class);
    return manager != null && manager.isIgnoringBatteryOptimizations(context.getPackageName());
  }
}
