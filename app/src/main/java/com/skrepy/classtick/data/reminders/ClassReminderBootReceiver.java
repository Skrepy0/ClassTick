package com.skrepy.classtick.data.reminders;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.UserManager;
import android.util.Log;
import androidx.annotation.Nullable;

/** Rebuilds future class alarms after system events without launching the activity. */
public final class ClassReminderBootReceiver extends BroadcastReceiver {
  private static final String TAG = "ClassReminderBootReceiver";

  @Override
  public void onReceive(Context context, @Nullable Intent intent) {
    if (context == null || intent == null) return;
    Log.i(TAG, "System event received: " + intent.getAction());
    UserManager users = context.getSystemService(UserManager.class);
    if (users != null && !users.isUserUnlocked()) {
      Log.i(TAG, "Waiting for USER_UNLOCKED before accessing schedule database and preferences");
      return;
    }
    PendingResult pendingResult = goAsync();
    ClassReminderCoordinator.reschedule(context, pendingResult::finish);
  }
}
