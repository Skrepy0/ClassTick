package com.skrepy.classtick.data.cleanup;

import android.content.Context;
import androidx.work.Constraints;
import androidx.work.ExistingPeriodicWorkPolicy;
import androidx.work.PeriodicWorkRequest;
import androidx.work.WorkManager;
import java.util.concurrent.TimeUnit;

public final class RecycleBinWorkScheduler {
  public static final String WORK_NAME = "recycle_bin_cleanup";
  public static final long INTERVAL_MILLIS = TimeUnit.DAYS.toMillis(1);
  public static final ExistingPeriodicWorkPolicy WORK_POLICY = ExistingPeriodicWorkPolicy.UPDATE;

  private RecycleBinWorkScheduler() {}

  static PeriodicWorkRequest buildDailyCleanupRequest() {
    return new PeriodicWorkRequest.Builder(
            RecycleBinCleanupWorker.class, 24, TimeUnit.HOURS, 12, TimeUnit.HOURS)
        .setConstraints(
            new Constraints.Builder()
                .setRequiresBatteryNotLow(true)
                .setRequiresDeviceIdle(true)
                .build())
        .setInitialDelay(1, TimeUnit.DAYS)
        .build();
  }

  public static void enqueueDailyCleanup(Context context) {
    PeriodicWorkRequest request = buildDailyCleanupRequest();
    WorkManager.getInstance(context.getApplicationContext())
        .enqueueUniquePeriodicWork(WORK_NAME, WORK_POLICY, request);
  }
}
