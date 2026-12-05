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
  private static final String[] DEFAULT_PERIOD_TIMES = {
    "08:00–08:45",
    "08:55–09:40",
    "10:00–10:45",
    "10:55–11:40",
    "14:30–15:15",
    "15:15–16:00",
    "16:10–16:55",
    "16:55–17:40",
    "19:00–19:45",
    "19:55–20:40",
    "20:50–21:35",
    "21:35–22:20"
  };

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
                          for (int number = 1; number <= DEFAULT_PERIOD_TIMES.length; number++) {
                            String[] range = DEFAULT_PERIOD_TIMES[number - 1].split("–", -1);
                            database.execSQL(
                                "INSERT INTO timetable_preset_period "
                                    + "(presetId,number,startTime,endTime) VALUES (?,?,?,?)",
                                new Object[] {presetId, number, range[0], range[1]});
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
