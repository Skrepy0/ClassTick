package com.skrepy.classtick.data.local;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class BuiltInPeriodDefinitionsTest {
  @Test
  public void freshInstallAndMigrationUseTheSamePeriods() {
    assertEquals(12, BuiltInPeriodDefinitions.PERIOD_TIMES.size());
    assertEquals("08:00–08:45", BuiltInPeriodDefinitions.PERIOD_TIMES.get(0));
    assertEquals("21:35–22:20", BuiltInPeriodDefinitions.PERIOD_TIMES.get(11));
    assertEquals(
        BuiltInPeriodDefinitions.PERIOD_TIMES,
        ScheduleDatabaseMigrations.builtInPeriodTimesForMigration());
  }
}
