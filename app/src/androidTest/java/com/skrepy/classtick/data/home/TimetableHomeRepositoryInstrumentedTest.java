package com.skrepy.classtick.data.home;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import androidx.room.Room;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.skrepy.classtick.data.local.CourseEntity;
import com.skrepy.classtick.data.local.CourseMeetingEntity;
import com.skrepy.classtick.data.local.MeetingWeekEntity;
import com.skrepy.classtick.data.local.PeriodEntity;
import com.skrepy.classtick.data.local.ScheduleDao;
import com.skrepy.classtick.data.local.ScheduleDatabase;
import com.skrepy.classtick.data.local.TimetableEntity;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AndroidJUnit4.class)
public class TimetableHomeRepositoryInstrumentedTest {
  @Test
  public void mapsSelectedWeekAndFallsBackToUsableTimetable() throws Exception {
    Context context = ApplicationProvider.getApplicationContext();
    ScheduleDatabase database =
        Room.inMemoryDatabaseBuilder(context, ScheduleDatabase.class).build();
    ExecutorService executor = Executors.newSingleThreadExecutor();
    try {
      Future<TimetableHomeSnapshot[]> snapshots =
          executor.submit(
              () -> {
                ScheduleDao dao = database.scheduleDao();
                dao.insertTimetable(
                    new TimetableEntity(
                        1,
                        "归档课表",
                        null,
                        "2026-02-23",
                        18,
                        1,
                        null,
                        null,
                        true,
                        null,
                        null,
                        1L,
                        1L));
                dao.insertTimetable(
                    new TimetableEntity(
                        2,
                        "当前课表",
                        null,
                        "2026-02-23",
                        18,
                        1,
                        null,
                        null,
                        false,
                        null,
                        null,
                        1L,
                        1L));
                dao.insertTimetable(
                    new TimetableEntity(
                        3,
                        "已删除课表",
                        null,
                        "2026-02-23",
                        18,
                        1,
                        null,
                        null,
                        false,
                        100L,
                        2_000L,
                        1L,
                        1L));
                dao.insertPeriod(new PeriodEntity(1, 2, 1, "第1节", "08:00", "08:45", null, true));
                dao.insertPeriod(new PeriodEntity(2, 2, 2, "第2节", "08:55", "09:40", null, true));
                dao.insertPeriod(new PeriodEntity(3, 2, 3, "第3节", "10:00", "10:45", null, true));
                dao.insertPeriod(new PeriodEntity(4, 2, 4, "第4节", "10:55", "11:40", null, true));
                dao.insertCourse(
                    new CourseEntity(
                        20, 2, "概率论", "#4A90E2", 2.5, "必修", null, null, null, 1L, 1L, false));
                dao.insertMeetings(
                    Arrays.asList(
                        new CourseMeetingEntity(
                            21,
                            20,
                            2,
                            CourseMeetingEntity.MODE_PERIODS,
                            1,
                            2,
                            null,
                            null,
                            "王老师",
                            "A101",
                            null),
                        new CourseMeetingEntity(
                            22,
                            20,
                            5,
                            CourseMeetingEntity.MODE_CLOCK_RANGE,
                            null,
                            null,
                            "14:00",
                            "14:50",
                            "李老师",
                            "B202",
                            null)));
                dao.insertMeetingWeeks(
                    Arrays.asList(
                        new MeetingWeekEntity(21, 1),
                        new MeetingWeekEntity(21, 2),
                        new MeetingWeekEntity(22, 2),
                        new MeetingWeekEntity(22, 3)));

                TimetableHomeRepository repository = new TimetableHomeRepository(dao);
                return new TimetableHomeSnapshot[] {
                  repository.load(1L, 2),
                  repository.load(2L, 1),
                  repository.load(null, 1),
                  repository.loadAll(2L, 1),
                  repository.loadAll(2L, 2)
                };
              });
      TimetableHomeSnapshot weekTwo = snapshots.get()[0];
      TimetableHomeSnapshot weekOne = snapshots.get()[1];
      TimetableHomeSnapshot withoutPreference = snapshots.get()[2];

      assertEquals(2L, weekTwo.timetable.id);
      assertTrue(weekTwo.replacedPreferredTimetable);
      assertEquals(2, weekTwo.entries.size());
      assertEquals(2, countCourse(weekTwo.entries, 20L));
      assertEquals("第1节–第2节", findEntry(weekTwo.entries, 2).periodLabel);
      assertEquals("08:00–09:40", findEntry(weekTwo.entries, 2).displayTime);
      assertEquals("14:00–14:50", findEntry(weekTwo.entries, 5).displayTime);

      assertEquals(1, weekOne.entries.size());
      assertEquals(2, weekOne.entries.get(0).dayOfWeek);
      assertEquals(2L, withoutPreference.timetable.id);
      assertTrue(withoutPreference.replacedPreferredTimetable);
      TimetableHomeSnapshot allInWeekOne = snapshots.get()[3];
      assertEquals(2, allInWeekOne.entries.size());
      assertEquals(1, findEntry(allInWeekOne.entries, 2).weekNumber);
      assertEquals(2, findEntry(allInWeekOne.entries, 5).weekNumber);
      TimetableHomeSnapshot allInWeekTwo = snapshots.get()[4];
      assertEquals(2, allInWeekTwo.entries.size());
      assertEquals(2, findEntry(allInWeekTwo.entries, 2).weekNumber);
      assertEquals(2, findEntry(allInWeekTwo.entries, 5).weekNumber);
    } finally {
      executor.shutdownNow();
      database.close();
    }
  }

  private static int countCourse(List<ScheduleEntry> entries, long courseId) {
    int count = 0;
    for (ScheduleEntry entry : entries) {
      if (entry.courseId == courseId) {
        count++;
      }
    }
    return count;
  }

  private static ScheduleEntry findEntry(List<ScheduleEntry> entries, int dayOfWeek) {
    for (ScheduleEntry entry : entries) {
      if (entry.dayOfWeek == dayOfWeek) {
        return entry;
      }
    }
    throw new AssertionError("Missing day " + dayOfWeek);
  }
}
