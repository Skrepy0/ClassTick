package com.skrepy.classtick.data.reminders;

import android.app.AlarmManager;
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
                      replaceAlarms(reminders);
                    } catch (RuntimeException error) {
                      Log.e(TAG, "Unable to reschedule class reminders", error);
                      replaceAlarms(Collections.emptyList());
                    } finally {
                      finish(completion);
                    }
                  }

                  @Override
                  public void onError(Throwable error) {
                    Log.e(TAG, "Unable to load active timetable", error);
                    replaceAlarms(Collections.emptyList());
                    finish(completion);
                  }
                });
          }

          @Override
          public void onError(Throwable error) {
            Log.e(TAG, "Unable to load reminder preference", error);
            replaceAlarms(Collections.emptyList());
            finish(completion);
          }
        });
  }

  private void finish(@Nullable Runnable completion) {
    preferencesStore.close();
    if (completion != null) completion.run();
  }

  public void cancelAll() {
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
    cancelPersistedAlarms();
    if (alarmManager == null || reminders == null || reminders.isEmpty()) {
      alarmPreferences.edit().putStringSet(SCHEDULED_IDENTITIES, Collections.emptySet()).apply();
      return;
    }
    Set<String> scheduled = new HashSet<>();
    for (ClassReminderScheduler.Reminder reminder : reminders) {
      if (reminder == null || reminder.identityKey == null) continue;
      try {
        PendingIntent pendingIntent = buildAlarmPendingIntent(reminder);
        scheduleAlarm(reminder.triggerAt.toEpochMilli(), pendingIntent);
        scheduled.add(reminder.identityKey);
      } catch (RuntimeException error) {
        Log.e(TAG, "Unable to schedule class reminder", error);
      }
    }
    alarmPreferences.edit().putStringSet(SCHEDULED_IDENTITIES, scheduled).apply();
  }

  private void scheduleAlarm(long triggerAtMillis, PendingIntent pendingIntent) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && alarmManager.canScheduleExactAlarms()) {
      try {
        alarmManager.setExactAndAllowWhileIdle(
            AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent);
        return;
      } catch (SecurityException error) {
        Log.w(TAG, "Exact alarm permission unavailable; using inexact alarm", error);
      }
    }
    alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent);
  }

  private void cancelPersistedAlarms() {
    if (alarmManager == null) return;
    Set<String> identities =
        new HashSet<>(alarmPreferences.getStringSet(SCHEDULED_IDENTITIES, Collections.emptySet()));
    for (String identityKey : identities) {
      try {
        alarmManager.cancel(buildAlarmPendingIntent(identityKey));
      } catch (RuntimeException error) {
        Log.e(TAG, "Unable to cancel class reminder", error);
      }
    }
  }

  private PendingIntent buildAlarmPendingIntent(ClassReminderScheduler.Reminder reminder) {
    Intent intent =
        new Intent(context, ClassReminderReceiver.class)
            .setAction(ClassReminderReceiver.ACTION_REMIND)
            .setData(Uri.parse(pendingIntentData(reminder.identityKey)))
            .putExtra(ReminderNotification.EXTRA_IDENTITY_KEY, reminder.identityKey)
            .putExtra(ReminderNotification.EXTRA_REQUEST_CODE, reminder.requestCode)
            .putExtra(ReminderNotification.EXTRA_COURSE_NAME, reminder.courseName)
            .putExtra(ReminderNotification.EXTRA_CLASS_START, reminder.classStart.toString())
            .putExtra(ReminderNotification.EXTRA_TEACHER, reminder.teacher)
            .putExtra(ReminderNotification.EXTRA_LOCATION, reminder.location);
    return PendingIntent.getBroadcast(
        context,
        reminder.requestCode,
        intent,
        PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
  }

  private PendingIntent buildAlarmPendingIntent(String identityKey) {
    Intent intent =
        new Intent(context, ClassReminderReceiver.class)
            .setAction(ClassReminderReceiver.ACTION_REMIND)
            .setData(Uri.parse(pendingIntentData(identityKey)));
    return PendingIntent.getBroadcast(
        context,
        requestCodeForIdentity(identityKey),
        intent,
        PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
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
