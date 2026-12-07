package com.skrepy.classtick.data.reminders;

import android.app.ActivityManager;
import android.app.AlarmManager;
import android.app.ApplicationExitInfo;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Build;
import android.util.Log;
import androidx.annotation.Nullable;
import com.skrepy.classtick.data.local.PeriodEntity;
import com.skrepy.classtick.data.local.ScheduleDao;
import com.skrepy.classtick.data.local.ScheduleDatabase;
import com.skrepy.classtick.data.local.TimetableEntity;
import com.skrepy.classtick.data.local.TimetablePresetEntity;
import com.skrepy.classtick.data.local.TimetablePresetPeriodEntity;
import com.skrepy.classtick.data.preferences.SchedulePreferences;
import com.skrepy.classtick.data.preferences.SchedulePreferencesStore;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Loads schedule data off the UI thread and owns Android alarm replacement. */
public final class ClassReminderCoordinator {
  private static final String TAG = "ClassReminderCoordinator";
  private static final String ALARM_PREFS = "class_reminder_alarms";
  private static final String SCHEDULED_IDENTITIES = "scheduled_identity_keys";
  private static final Object ALARM_LOCK = new Object();
  private static long latestGeneration;
  private static boolean processDiagnosticsLogged;
  private long generation;

  private final Context context;
  private final ScheduleDao scheduleDao;
  private final AlarmManager alarmManager;
  private final ClassReminderScheduler scheduler;
  private final SharedPreferences alarmPreferences;
  private final SchedulePreferencesStore preferencesStore;

  public ClassReminderCoordinator(Context context) {
    Context applicationContext = context.getApplicationContext();
    this.context = applicationContext;
    this.scheduleDao = ScheduleDatabase.getInstance(applicationContext).scheduleDao();
    this.alarmManager = applicationContext.getSystemService(AlarmManager.class);
    this.scheduler = new ClassReminderScheduler();
    this.alarmPreferences =
        applicationContext.getSharedPreferences(ALARM_PREFS, Context.MODE_PRIVATE);
    this.preferencesStore = new SchedulePreferencesStore(applicationContext);
  }

  public static void reschedule(Context context) {
    reschedule(context, null);
  }

  public static void reschedule(Context context, @Nullable Runnable completion) {
    if (context == null) {
      if (completion != null) completion.run();
      return;
    }
    try {
      new ClassReminderCoordinator(context).reschedule(completion);
    } catch (RuntimeException error) {
      Log.e(TAG, "Unable to initialize class reminder scheduling", error);
      if (completion != null) completion.run();
    }
  }

  public static String pendingIntentData(String identityKey) {
    return identityKey;
  }

  public void reschedule() {
    reschedule((Runnable) null);
  }

  private void reschedule(@Nullable Runnable completion) {
    Log.i(
        TAG,
        "Background access: manufacturer="
            + Build.MANUFACTURER
            + ", restricted="
            + ClassReminderAccess.isBackgroundRestricted(context)
            + ", batteryExempt="
            + ClassReminderAccess.isBatteryExempt(context));
    synchronized (ALARM_LOCK) {
      generation = ++latestGeneration;
    }
    Log.i(
        TAG,
        "Reschedule requested: generation=" + generation + ", pid=" + android.os.Process.myPid());
    preferencesStore.readClassReminderMinutes(
        new SchedulePreferencesStore.ClassReminderMinutesCallback() {
          @Override
          public void onLoaded(int leadMinutes) {
            preferencesStore.readActiveTimetableId(
                new SchedulePreferencesStore.ActiveTimetableCallback() {
                  @Override
                  public void onLoaded(@Nullable Long timetableId) {
                    try {
                      if (leadMinutes <= SchedulePreferences.MIN_CLASS_REMINDER_MINUTES) {
                        replaceAlarms(Collections.emptyList());
                        return;
                      }
                      TimetableEntity timetable = loadTimetable(timetableId);
                      if (timetable == null) {
                        replaceAlarms(Collections.emptyList());
                        return;
                      }
                      List<PeriodEntity> periods = loadPeriods(timetable);
                      List<ScheduleDao.CourseWithMeetings> courses =
                          scheduleDao.findCoursesWithMeetingsForTimetable(timetable.id);
                      List<ClassReminderScheduler.Reminder> reminders =
                          scheduler.calculateReminders(timetable, courses, periods, leadMinutes);
                      Log.i(
                          TAG,
                          "Rescheduling "
                              + reminders.size()
                              + " class reminders for timetable "
                              + timetable.id
                              + " with lead "
                              + leadMinutes
                              + " minutes");
                      replaceAlarms(reminders);
                    } catch (RuntimeException error) {
                      Log.e(TAG, "Unable to reschedule class reminders", error);
                    } finally {
                      finish(completion);
                    }
                  }

                  @Override
                  public void onError(Throwable error) {
                    Log.e(TAG, "Unable to load active timetable", error);
                    finish(completion);
                  }
                });
          }

          @Override
          public void onError(Throwable error) {
            Log.e(TAG, "Unable to load reminder preference", error);
            finish(completion);
          }
        });
  }

  private void finish(@Nullable Runnable completion) {
    preferencesStore.close();
    if (completion != null) completion.run();
  }

  public void cancelAll() {
    synchronized (ALARM_LOCK) {
      generation = ++latestGeneration;
    }
    replaceAlarms(Collections.emptyList());
    preferencesStore.close();
  }

  @Nullable
  private TimetableEntity loadTimetable(@Nullable Long timetableId) {
    TimetableEntity timetable =
        timetableId == null ? null : scheduleDao.findTimetableById(timetableId);
    if (isUsableTimetable(timetable)) return timetable;
    timetable = scheduleDao.findFirstAvailableTimetable();
    return isUsableTimetable(timetable) ? timetable : null;
  }

  private static boolean isUsableTimetable(@Nullable TimetableEntity timetable) {
    return timetable != null && timetable.deletedAt == null && !timetable.archived;
  }

  private List<PeriodEntity> loadPeriods(TimetableEntity timetable) {
    TimetablePresetEntity preset = null;
    if (timetable.presetId > 0) preset = scheduleDao.findPresetById(timetable.presetId);
    if (preset == null) preset = scheduleDao.findBuiltInPreset();
    if (preset != null) {
      List<TimetablePresetPeriodEntity> presetPeriods = scheduleDao.findPresetPeriods(preset.id);
      if (presetPeriods != null && !presetPeriods.isEmpty()) {
        List<PeriodEntity> result = new ArrayList<>();
        for (TimetablePresetPeriodEntity period : presetPeriods) {
          if (period == null || !period.hasValidTimeRange()) continue;
          result.add(
              new PeriodEntity(
                  0L,
                  timetable.id,
                  period.number,
                  null,
                  period.startTime,
                  period.endTime,
                  null,
                  true));
        }
        if (!result.isEmpty()) return result;
      }
    }

    // Compatibility fallback for older/imported timetables without preset periods.
    List<PeriodEntity> periods = scheduleDao.findPeriodsForTimetable(timetable.id);
    return periods == null ? Collections.emptyList() : periods;
  }

  private void replaceAlarms(List<ClassReminderScheduler.Reminder> reminders) {
    synchronized (ALARM_LOCK) {
      if (generation != latestGeneration) {
        Log.d(
            TAG,
            "Skipping stale reschedule: generation=" + generation + ", latest=" + latestGeneration);
        return;
      }
      replaceAlarmsLocked(reminders);
    }
  }

  private void replaceAlarmsLocked(List<ClassReminderScheduler.Reminder> reminders) {
    Set<String> previous =
        new HashSet<>(alarmPreferences.getStringSet(SCHEDULED_IDENTITIES, Collections.emptySet()));
    logProcessDiagnostics(previous);
    if (alarmManager == null || reminders == null || reminders.isEmpty()) {
      cancelPersistedAlarms(previous);
      alarmPreferences.edit().putStringSet(SCHEDULED_IDENTITIES, Collections.emptySet()).apply();
      return;
    }
    Set<String> scheduled = new HashSet<>();
    for (ClassReminderScheduler.Reminder reminder : reminders) {
      if (reminder == null || reminder.identityKey == null) continue;
      try {
        PendingIntent pendingIntent = buildAlarmPendingIntent(reminder);
        scheduleAlarm(reminder.triggerAt.toEpochMilli(), pendingIntent);
        cancelLegacyAlarm(reminder.identityKey);
        Log.d(
            TAG,
            "Scheduled "
                + reminder.identityKey
                + " at "
                + reminder.triggerAt.atZone(java.time.ZoneId.systemDefault()));
        scheduled.add(reminder.identityKey);
      } catch (RuntimeException error) {
        Log.e(TAG, "Unable to schedule class reminder", error);
        if (previous.contains(reminder.identityKey)) scheduled.add(reminder.identityKey);
      }
    }
    previous.removeAll(scheduled);
    cancelPersistedAlarms(previous);
    alarmPreferences.edit().putStringSet(SCHEDULED_IDENTITIES, scheduled).apply();
    Log.i(
        TAG,
        "Alarm replacement complete: registered="
            + scheduled.size()
            + ", removed="
            + previous.size());
  }

  private void logProcessDiagnostics(Set<String> previous) {
    // Called off the main thread under ALARM_LOCK, before replacement changes the evidence.
    if (processDiagnosticsLogged) return;
    processDiagnosticsLogged = true;
    try {
      int retained = 0;
      for (String identity : previous) {
        if (findAlarmPendingIntent(context, identity) != null) retained++;
      }
      Log.i(
          TAG,
          "Cold-process reminder evidence: pid="
              + android.os.Process.myPid()
              + ", persisted="
              + previous.size()
              + ", retainedPendingIntents="
              + retained
              + ". PendingIntent existence does not prove an alarm is still registered.");
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        ActivityManager activityManager = context.getSystemService(ActivityManager.class);
        if (activityManager == null) return;
        List<ApplicationExitInfo> exits =
            activityManager.getHistoricalProcessExitReasons(context.getPackageName(), 0, 3);
        for (ApplicationExitInfo exit : exits) {
          Log.i(
              TAG,
              "Previous process exit: pid="
                  + exit.getPid()
                  + ", timestamp="
                  + java.time.Instant.ofEpochMilli(exit.getTimestamp())
                      .atZone(java.time.ZoneId.systemDefault())
                  + ", reason="
                  + exit.getReason()
                  + ", status="
                  + exit.getStatus()
                  + ", importance="
                  + exit.getImportance());
        }
      }
    } catch (RuntimeException error) {
      // Diagnostic access must never prevent reminders from being registered.
      Log.w(TAG, "Unable to inspect previous process/reminder state", error);
    }
  }

  private void scheduleAlarm(long triggerAtMillis, PendingIntent pendingIntent) {
    // Android 11 and below do not gate exact alarms behind a runtime app-op.
    // Prefer an exact idle-safe alarm there as well; using the inexact API on
    // those versions can delay short lead times until the app is opened again.
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmManager.canScheduleExactAlarms()) {
      try {
        /*
         * ColorOS/Oplus can defer RTC_WAKEUP alarms while the app is frozen,
         * even when setExactAndAllowWhileIdle() succeeds. AlarmClockInfo is
         * the system's user-visible exact alarm path and is allowed to wake
         * the device from idle. The notification itself is still delivered
         * by ClassReminderReceiver; the show intent only handles tapping the
         * system alarm indicator.
         */
        alarmManager.setAlarmClock(
            new AlarmManager.AlarmClockInfo(triggerAtMillis, buildAlarmShowIntent()),
            pendingIntent);
        Log.d(
            TAG,
            "AlarmManager accepted AlarmClock: triggerAtMillis="
                + triggerAtMillis
                + ", inMillis="
                + (triggerAtMillis - System.currentTimeMillis()));
        return;
      } catch (SecurityException error) {
        Log.w(TAG, "AlarmClock exact permission unavailable; trying exact idle alarm", error);
        try {
          alarmManager.setExactAndAllowWhileIdle(
              AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent);
          return;
        } catch (SecurityException exactError) {
          Log.w(TAG, "Exact alarm permission unavailable; using inexact alarm", exactError);
        }
      }
    }
    Log.w(
        TAG,
        "Exact alarm access is unavailable; scheduling an idle-safe inexact reminder. "
            + "Grant SCHEDULE_EXACT_ALARM for precise short lead times.");
    alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent);
  }

  private PendingIntent buildAlarmShowIntent() {
    Intent showIntent =
        context.getPackageManager().getLaunchIntentForPackage(context.getPackageName());
    if (showIntent == null) {
      showIntent =
          new Intent(Intent.ACTION_MAIN)
              .setPackage(context.getPackageName())
              .addCategory(Intent.CATEGORY_LAUNCHER);
    }
    showIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
    return PendingIntent.getActivity(
        context, 0, showIntent, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
  }

  private void cancelPersistedAlarms(Set<String> identities) {
    if (alarmManager == null) return;
    for (String identityKey : identities) {
      try {
        PendingIntent existing = findAlarmPendingIntent(context, identityKey);
        if (existing != null) alarmManager.cancel(existing);
        cancelLegacyAlarm(identityKey);
      } catch (RuntimeException error) {
        Log.e(TAG, "Unable to cancel class reminder", error);
      }
    }
  }

  private PendingIntent buildAlarmPendingIntent(ClassReminderScheduler.Reminder reminder) {
    Intent intent =
        alarmIntent(context, reminder.identityKey)
            .putExtra(ReminderNotification.EXTRA_IDENTITY_KEY, reminder.identityKey)
            .putExtra(ReminderNotification.EXTRA_REQUEST_CODE, reminder.requestCode)
            .putExtra(ReminderNotification.EXTRA_COURSE_NAME, reminder.courseName)
            .putExtra(ReminderNotification.EXTRA_CLASS_START, reminder.classStart.toString())
            .putExtra(
                ClassReminderReceiver.EXTRA_TRIGGER_AT_MILLIS, reminder.triggerAt.toEpochMilli())
            .putExtra(ClassReminderReceiver.EXTRA_REGISTERED_AT_MILLIS, System.currentTimeMillis())
            .putExtra(ReminderNotification.EXTRA_TEACHER, reminder.teacher)
            .putExtra(ReminderNotification.EXTRA_LOCATION, reminder.location);
    return PendingIntent.getBroadcast(
        context,
        reminder.requestCode,
        intent,
        PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
  }

  @Nullable
  static PendingIntent findAlarmPendingIntent(Context context, String identityKey) {
    return PendingIntent.getBroadcast(
        context,
        requestCodeForIdentity(identityKey),
        alarmIntent(context, identityKey),
        PendingIntent.FLAG_NO_CREATE | PendingIntent.FLAG_IMMUTABLE);
  }

  static Intent alarmIntent(Context context, String identityKey) {
    // Time-sensitive alarm broadcasts must not wait in the cached-process queue.
    return new Intent(context, ClassReminderReceiver.class)
        .setAction(ClassReminderReceiver.ACTION_REMIND)
        .setData(Uri.parse(pendingIntentData(identityKey)))
        .addFlags(Intent.FLAG_RECEIVER_FOREGROUND);
  }

  private void cancelLegacyAlarm(String identityKey) {
    // UPDATE_CURRENT replaces extras, but does not upgrade an existing Intent's flags.
    PendingIntent legacy =
        PendingIntent.getBroadcast(
            context,
            requestCodeForIdentity(identityKey),
            alarmIntent(context, identityKey).setAction(ClassReminderReceiver.ACTION_REMIND_LEGACY),
            PendingIntent.FLAG_NO_CREATE | PendingIntent.FLAG_IMMUTABLE);
    if (legacy != null) alarmManager.cancel(legacy);
  }

  private static int requestCodeForIdentity(String identityKey) {
    if (identityKey == null) return 0;
    String[] parts = identityKey.split(":", -1);
    if (parts.length == 5 && "class-reminder".equals(parts[0])) {
      try {
        return ClassReminderScheduler.requestCode(
            Long.parseLong(parts[1]),
            Long.parseLong(parts[2]),
            Long.parseLong(parts[3]),
            java.time.LocalDate.parse(parts[4]));
      } catch (RuntimeException ignored) {
        // Fall through to a stable best-effort cancellation key.
      }
    }
    return identityKey.hashCode() & Integer.MAX_VALUE;
  }
}
