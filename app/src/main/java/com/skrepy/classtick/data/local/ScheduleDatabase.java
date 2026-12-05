package com.skrepy.classtick.data.local;

import android.content.Context;
import android.database.Cursor;
import androidx.room.Database;
import androidx.room.Room;
import androidx.room.RoomDatabase;

@Database(
    entities = {
      TimetablePresetEntity.class,
      TimetablePresetPeriodEntity.class,
      TimetableEntity.class,
      PeriodEntity.class,
      CourseEntity.class,
      CourseMeetingEntity.class,
      MeetingWeekEntity.class
    },
    version = 3,
    exportSchema = false)
public abstract class ScheduleDatabase extends RoomDatabase {
  private static volatile ScheduleDatabase instance;

  public abstract ScheduleDao scheduleDao();

  public static ScheduleDatabase getInstance(Context context) {
    ScheduleDatabase localInstance = instance;
    if (localInstance == null) {
      synchronized (ScheduleDatabase.class) {
        localInstance = instance;
        if (localInstance == null) {
          localInstance =
              Room.databaseBuilder(
                      context.getApplicationContext(), ScheduleDatabase.class, "schedule.db")
                  .addMigrations(
                       ScheduleDatabaseMigrations.MIGRATION_1_2,
                       ScheduleDatabaseMigrations.MIGRATION_2_3)
                  .addCallback(
                      new RoomDatabase.Callback() {
                        @Override
                        public void onCreate(androidx.sqlite.db.SupportSQLiteDatabase database) {
                          long now = System.currentTimeMillis();
                          database.execSQL(
                              "INSERT INTO timetable_preset "
                                  + "(name,totalWeeks,builtIn,createdAt,updatedAt) VALUES "
                                  + "('默认',16,1,?,?)",
                              new Object[] {now, now});
                          long presetId;
                          try (Cursor cursor = database.query("SELECT last_insert_rowid()", null)) {
                            presetId = cursor.moveToFirst() ? cursor.getLong(0) : 1L;
                          }
                          for (int number = 1; number <= 12; number++) {
                            int startMinutes = 8 * 60 + (number - 1) * 50;
                            int endMinutes = startMinutes + 45;
                            String start =
                                String.format(
                                    java.util.Locale.ROOT,
                                    "%02d:%02d",
                                    startMinutes / 60,
                                    startMinutes % 60);
                            String end =
                                String.format(
                                    java.util.Locale.ROOT,
                                    "%02d:%02d",
                                    endMinutes / 60,
                                    endMinutes % 60);
                            database.execSQL(
                                "INSERT INTO timetable_preset_period "
                                    + "(presetId,number,startTime,endTime) VALUES (?,?,?,?)",
                                new Object[] {presetId, number, start, end});
                          }
                        }
                      })
                  .build();
          instance = localInstance;
        }
      }
    }
    return localInstance;
  }
}
