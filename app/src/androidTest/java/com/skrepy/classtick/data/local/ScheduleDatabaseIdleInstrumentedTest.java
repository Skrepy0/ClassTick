package com.skrepy.classtick.data.local;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.os.SystemClock;
import android.util.Log;
import androidx.annotation.OptIn;
import androidx.room.ExperimentalRoomApi;
import androidx.room.Room;
import androidx.room.RoomDatabase;
import androidx.sqlite.db.SupportSQLiteDatabase;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AndroidJUnit4.class)
public class ScheduleDatabaseIdleInstrumentedTest {
  @Test
  public void freshProductionDatabaseSeedsPresetAndReopensWithoutDuplicatingIt() {
    Context context = ApplicationProvider.getApplicationContext();
    String name = "fresh-test-" + System.nanoTime() + ".db";
    try {
      for (int opening = 0; opening < 2; opening++) {
        ScheduleDatabase database = ScheduleDatabase.create(context, name);
        try {
          ScheduleDao dao = database.scheduleDao();
          TimetablePresetEntity preset = dao.findBuiltInPreset();
          assertNotNull(preset);
          assertEquals(1, dao.findAllPresets().size());
          assertEquals(16, preset.totalWeeks);
          List<TimetablePresetPeriodEntity> periods = dao.findPresetPeriods(preset.id);
          assertEquals(BuiltInPeriodDefinitions.PERIOD_TIMES.size(), periods.size());
          for (int index = 0; index < periods.size(); index++) {
            TimetablePresetPeriodEntity period = periods.get(index);
            assertEquals(index + 1, period.number);
            assertEquals(preset.id, period.presetId);
            assertTrue(period.hasValidTimeRange());
            assertEquals(
                BuiltInPeriodDefinitions.PERIOD_TIMES.get(index),
                period.startTime + "\u2013" + period.endTime);
          }
          assertTrue(dao.findAllTimetables().isEmpty());
        } finally {
          database.close();
        }
      }
    } finally {
      context.deleteDatabase(name);
    }
  }

  @OptIn(markerClass = ExperimentalRoomApi.class)
  @Test
  public void idleConnectionClosesAndExistingDaoReopensItWithDataIntact() {
    Context context = ApplicationProvider.getApplicationContext();
    String name = "idle-test-" + System.nanoTime() + ".db";
    AtomicReference<SupportSQLiteDatabase> connection = new AtomicReference<>();
    ScheduleDatabase database =
        Room.databaseBuilder(context, ScheduleDatabase.class, name)
            .setAutoCloseTimeout(100, TimeUnit.MILLISECONDS)
            .addCallback(
                new RoomDatabase.Callback() {
                  @Override
                  public void onOpen(SupportSQLiteDatabase opened) {
                    connection.set(opened);
                  }
                })
            .build();
    try {
      ScheduleDao dao = database.scheduleDao();
      long id =
          dao.insertTimetable(
              new TimetableEntity(
                  0,
                  "Idle test",
                  null,
                  "2026-12-07",
                  16,
                  1,
                  null,
                  null,
                  false,
                  null,
                  null,
                  1L,
                  1L));
      assertEquals("Idle test", dao.findTimetableById(id).name);
      SupportSQLiteDatabase opened = connection.get();
      assertTrue(opened.isOpen());
      long deadline = SystemClock.uptimeMillis() + TimeUnit.SECONDS.toMillis(5);
      while (opened.isOpen() && SystemClock.uptimeMillis() < deadline) {
        SystemClock.sleep(20);
      }
      assertFalse(opened.isOpen());
      Log.i("BackgroundResourcesTest", "Idle database connections: 1 -> 0");
      assertEquals("Idle test", dao.findTimetableById(id).name);
      assertTrue(connection.get().isOpen());
    } finally {
      database.close();
      context.deleteDatabase(name);
    }
  }
}
