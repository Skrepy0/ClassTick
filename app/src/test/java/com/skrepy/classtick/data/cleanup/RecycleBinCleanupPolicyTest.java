package com.skrepy.classtick.data.cleanup;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import androidx.work.ExistingPeriodicWorkPolicy;
import java.util.concurrent.TimeUnit;
import org.junit.Test;

public class RecycleBinCleanupPolicyTest {
  @Test
  public void onlyDuePurgeTimesAreSelected() {
    assertTrue(RecycleBinCleanupPolicy.isDue(1_000L, 1_000L));
    assertTrue(RecycleBinCleanupPolicy.isDue(500L, 1_000L));
    assertFalse(RecycleBinCleanupPolicy.isDue(1_001L, 1_000L));
    assertFalse(RecycleBinCleanupPolicy.isDue(null, 1_000L));
  }

  @Test
  public void schedulerUsesOneDailyWorkName() {
    assertEquals("recycle_bin_cleanup", RecycleBinWorkScheduler.WORK_NAME);
    assertEquals(ExistingPeriodicWorkPolicy.UPDATE, RecycleBinWorkScheduler.WORK_POLICY);
    assertEquals(TimeUnit.DAYS.toMillis(1), RecycleBinWorkScheduler.INTERVAL_MILLIS);
    assertEquals(
        RecycleBinWorkScheduler.INTERVAL_MILLIS,
        RecycleBinWorkScheduler.buildDailyCleanupRequest().getWorkSpec().intervalDuration);
  }

  @Test
  public void cleanupWaitsForIdleAndHealthyBatteryWithABatchingWindow() {
    androidx.work.impl.model.WorkSpec spec =
        RecycleBinWorkScheduler.buildDailyCleanupRequest().getWorkSpec();
    assertTrue(spec.constraints.requiresDeviceIdle());
    assertTrue(spec.constraints.requiresBatteryNotLow());
    assertEquals(TimeUnit.HOURS.toMillis(12), spec.flexDuration);
    assertEquals(TimeUnit.DAYS.toMillis(1), spec.initialDelay);
  }
}
