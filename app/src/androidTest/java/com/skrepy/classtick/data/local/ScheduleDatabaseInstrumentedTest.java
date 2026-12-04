package com.skrepy.classtick.data.local;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;

import android.content.Context;
import androidx.room.Room;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import java.util.Arrays;
import java.util.List;
import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AndroidJUnit4.class)
public class ScheduleDatabaseInstrumentedTest {
  @Test
  public void oneCourseCanHaveTwoIndependentMeetings() {
    Context context = ApplicationProvider.getApplicationContext();
    ScheduleDatabase database =
        Room.inMemoryDatabaseBuilder(context, ScheduleDatabase.class)
            .allowMainThreadQueries()
            .build();
    ScheduleDao dao = database.scheduleDao();

    dao.insertTimetable(
        new TimetableEntity(
            1, "2026 春季学期", null, "2026-02-23", 18, 1, null, null, false, null, null, 1L, 1L));
    dao.insertCourse(
        new CourseEntity(1, 1, "概率论", "#4A90E2", 2.5, "必修", null, null, null, 1L, 1L, false));
    dao.insertMeetings(
        Arrays.asList(
            new CourseMeetingEntity(
                1, 1, 2, CourseMeetingEntity.MODE_PERIODS, 1, 2, null, null, "王老师", "A101", null),
            new CourseMeetingEntity(
                2, 1, 5, CourseMeetingEntity.MODE_PERIODS, 3, 4, null, null, "李老师", "B202", null)));
    dao.insertMeetingWeeks(
        Arrays.asList(
            new MeetingWeekEntity(1, 1),
            new MeetingWeekEntity(1, 2),
            new MeetingWeekEntity(2, 1),
            new MeetingWeekEntity(2, 3)));

    ScheduleDao.CourseWithMeetings result = dao.findCourseWithMeetings(1);

    assertNotNull(result);
    assertEquals(1, dao.findCoursesForTimetable(1).size());
    assertEquals("概率论", result.course.name);
    assertEquals(2, result.meetings.size());
    assertEquals("A101", findMeeting(result.meetings, 1).meeting.location);
    assertEquals("B202", findMeeting(result.meetings, 2).meeting.location);
    assertEquals(2, findMeeting(result.meetings, 1).weeks.size());
    assertEquals(2, findMeeting(result.meetings, 2).weeks.size());

    database.close();
  }

  @Test(expected = IllegalArgumentException.class)
  public void invalidMeetingCannotBeInserted() {
    Context context = ApplicationProvider.getApplicationContext();
    ScheduleDatabase database =
        Room.inMemoryDatabaseBuilder(context, ScheduleDatabase.class)
            .allowMainThreadQueries()
            .build();
    try {
      ScheduleDao dao = database.scheduleDao();
      dao.insertTimetable(
          new TimetableEntity(
              5, "校验课表", null, "2026-02-23", 18, 1, null, null, false, null, null, 1L, 1L));
      dao.insertCourse(
          new CourseEntity(5, 5, "校验课程", "#4A90E2", null, null, null, null, null, 1L, 1L, false));
      dao.insertMeetings(
          Arrays.asList(
              new CourseMeetingEntity(
                  5,
                  5,
                  2,
                  CourseMeetingEntity.MODE_PERIODS,
                  1,
                  2,
                  "09:00",
                  "10:00",
                  null,
                  null,
                  null)));
    } finally {
      database.close();
    }
  }

  @Test
  public void dueRecycleBinEntryIsPurgedWithChildren() {
    Context context = ApplicationProvider.getApplicationContext();
    ScheduleDatabase database =
        Room.inMemoryDatabaseBuilder(context, ScheduleDatabase.class)
            .allowMainThreadQueries()
            .build();
    ScheduleDao dao = database.scheduleDao();
    dao.insertTimetable(
        new TimetableEntity(
            3, "已到期课表", null, "2026-02-23", 18, 1, null, null, false, 100L, 500L, 1L, 1L));
    dao.insertTimetable(
        new TimetableEntity(
            4, "未来课表", null, "2026-02-23", 18, 1, null, null, false, 100L, 2_000L, 1L, 1L));
    dao.insertCourse(
        new CourseEntity(3, 3, "待清理课程", "#4A90E2", null, null, null, null, null, 1L, 1L, false));
    dao.insertMeetings(
        Arrays.asList(
            new CourseMeetingEntity(
                3, 3, 2, CourseMeetingEntity.MODE_PERIODS, 1, 2, null, null, null, null, null)));
    dao.insertMeetingWeeks(Arrays.asList(new MeetingWeekEntity(3, 1)));

    assertEquals(1, dao.purgeDueTimetables(1_000L));
    assertEquals(0, dao.purgeDueTimetables(1_000L));
    assertEquals(1, dao.findRecycleBinTimetables().size());
    assertEquals(1, dao.findRecycleBinTimetables(1_000L).size());
    if (dao.findCourseWithMeetings(3) != null) {
      throw new AssertionError("Due timetable children were not cascaded");
    }

    database.close();
  }

  @Test
  public void futureRecycleBinEntryRemainsQueryable() {
    Context context = ApplicationProvider.getApplicationContext();
    ScheduleDatabase database =
        Room.inMemoryDatabaseBuilder(context, ScheduleDatabase.class)
            .allowMainThreadQueries()
            .build();
    ScheduleDao dao = database.scheduleDao();
    dao.insertTimetable(
        new TimetableEntity(
            2, "待恢复课表", null, "2026-02-23", 18, 1, null, null, false, 100L, 2_000L, 1L, 1L));

    List<TimetableEntity> recycleBin = dao.findRecycleBinTimetables(1_000L);

    assertEquals(1, recycleBin.size());
    assertEquals(2, recycleBin.get(0).id);
    database.close();
  }

  private static ScheduleDao.MeetingWithWeeks findMeeting(
      List<ScheduleDao.MeetingWithWeeks> meetings, long id) {
    for (ScheduleDao.MeetingWithWeeks meeting : meetings) {
      if (meeting.meeting.id == id) {
        return meeting;
      }
    }
    throw new AssertionError("Missing meeting " + id);
  }
}
