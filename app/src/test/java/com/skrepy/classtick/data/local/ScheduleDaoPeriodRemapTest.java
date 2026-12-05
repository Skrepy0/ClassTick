package com.skrepy.classtick.data.local;

import static org.junit.Assert.assertEquals;

import java.util.Arrays;
import org.junit.Test;

public class ScheduleDaoPeriodRemapTest {
  @Test
  public void shiftsFollowingPeriodsAfterMiddleDeletion() {
    assertEquals(Integer.valueOf(2), ScheduleDao.remapPeriod(2, Arrays.asList(2), 4));
    assertEquals(Integer.valueOf(2), ScheduleDao.remapPeriod(3, Arrays.asList(2), 4));
    assertEquals(Integer.valueOf(3), ScheduleDao.remapPeriod(4, Arrays.asList(2), 4));
  }

  @Test
  public void mapsDeletedRangeToNearestRemainingPeriod() {
    assertEquals(Integer.valueOf(2), ScheduleDao.remapPeriod(2, Arrays.asList(2, 3), 4));
    assertEquals(Integer.valueOf(2), ScheduleDao.remapPeriod(3, Arrays.asList(2, 3), 4));
    assertEquals(Integer.valueOf(2), ScheduleDao.remapPeriod(4, Arrays.asList(2, 3), 4));
  }
}
