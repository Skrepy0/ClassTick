package com.skrepy.classtick.data.cleanup;

import android.content.Context;
import androidx.annotation.NonNull;
import androidx.work.Worker;
import androidx.work.WorkerParameters;
import com.skrepy.classtick.data.local.ScheduleDatabase;

public class RecycleBinCleanupWorker extends Worker {
  public RecycleBinCleanupWorker(@NonNull Context context, @NonNull WorkerParameters workerParams) {
    super(context, workerParams);
  }

  @NonNull
  @Override
  public Result doWork() {
    ScheduleDatabase.getInstance(getApplicationContext())
        .scheduleDao()
        .purgeDueTimetables(System.currentTimeMillis());
    return Result.success();
  }
}
