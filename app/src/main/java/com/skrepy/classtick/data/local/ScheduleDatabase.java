package com.skrepy.classtick.data.local;

import android.content.Context;
import androidx.room.Database;
import androidx.room.Room;
import androidx.room.RoomDatabase;

@Database(
    entities = {
      TimetableEntity.class,
      PeriodEntity.class,
      CourseEntity.class,
      CourseMeetingEntity.class,
      MeetingWeekEntity.class
    },
    version = 1,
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
                  .build();
          instance = localInstance;
        }
      }
    }
    return localInstance;
  }
}
