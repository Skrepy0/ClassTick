package com.skrepy.classtick.data.local;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class ScheduleDatabaseMigrationTest {
  @Test
  public void presetStoresNameWeeksAndBuiltInFlag() {
    TimetablePresetEntity preset = new TimetablePresetEntity(1L, "默认作息", 16, true, 10L, 11L);

    assertEquals("默认作息", preset.name);
    assertEquals(16, preset.totalWeeks);
    assertTrue(preset.builtIn);
    assertEquals(10L, preset.createdAt);
    assertEquals(11L, preset.updatedAt);
  }

  @Test
  public void presetNameMigrationIsRegistered() {
    assertNotNull(ScheduleDatabaseMigrations.MIGRATION_2_3);
    assertEquals(2, ScheduleDatabaseMigrations.MIGRATION_2_3.startVersion);
    assertEquals(3, ScheduleDatabaseMigrations.MIGRATION_2_3.endVersion);
  }

  @Test
  public void timetableAndPeriodCarryPresetBinding() {
    TimetableEntity timetable =
        new TimetableEntity(
            1L, 7L, "课程表", null, "2026-09-14", 16, 1, null, null, false, null, null, 10L, 11L);
    TimetablePresetPeriodEntity period =
        new TimetablePresetPeriodEntity(2L, 7L, 1, "08:00", "08:45");

    assertEquals(7L, timetable.presetId);
    assertEquals(7L, period.presetId);
    assertFalse(timetable.name.isEmpty());
  }
}
