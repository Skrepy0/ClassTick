package com.skrepy.classtick.data.reminders;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

import com.skrepy.classtick.data.local.CourseEntity;
import com.skrepy.classtick.data.local.CourseMeetingEntity;
import com.skrepy.classtick.data.local.MeetingWeekEntity;
import com.skrepy.classtick.data.local.PeriodEntity;
import com.skrepy.classtick.data.local.ScheduleDao;
import com.skrepy.classtick.data.local.TimetableEntity;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import org.junit.Test;

public class ClassReminderSchedulerTest {
  private static final Clock NOW =
      Clock.fixed(Instant.parse("2026-12-07T08:00:00Z"), ZoneOffset.UTC);

  @Test
  public void zeroMinutesDisablesReminders() {
    assertTrue(
        scheduler()
            .calculateReminders(timetable(), Collections.singletonList(course(3, 1)), periods(), 0)
            .isEmpty());
  }

  @Test
  public void leadMinutesSubtractFromClassStart() {
    List<ClassReminderScheduler.Reminder> reminders =
        scheduler()
            .calculateReminders(timetable(), Collections.singletonList(course(3, 1)), periods(), 7);

    assertEquals(1, reminders.size());
    assertEquals(Instant.parse("2026-12-09T08:53:00Z"), reminders.get(0).triggerAt);
    assertEquals("class-reminder:1:10:20:2026-12-09", reminders.get(0).getIdentityKey());
  }

  @Test
  public void springForwardReminderDoesNotFireAfterClassStarts() {
    assertSundayReminder("2026-03-02", "03:05", "2026-03-08T06:55:00Z");
  }

  @Test
  public void fallBackReminderUsesTheSecondOccurrenceOfTheRepeatedHour() {
    assertSundayReminder("2026-10-26", "02:05", "2026-11-01T06:55:00Z");
  }

  private static void assertSundayReminder(String firstMonday, String startTime, String expected) {
    ZoneId zone = ZoneId.of("America/New_York");
    TimetableEntity timetable = timetable();
    timetable.startDate = firstMonday;
    Clock clock = Clock.fixed(LocalDate.parse(firstMonday).atStartOfDay(zone).toInstant(), zone);
    ScheduleDao.CourseWithMeetings course = course(7, 1);
    course.meetings.get(0).meeting.startTime = startTime;

    List<ClassReminderScheduler.Reminder> reminders =
        new ClassReminderScheduler(clock, zone)
            .calculateReminders(timetable, Collections.singletonList(course), periods(), 10);

    assertEquals(1, reminders.size());
    assertEquals(Instant.parse(expected), reminders.get(0).triggerAt);
  }

  @Test
  public void todayAndTomorrowAreIncludedWhenTriggerIsStillFuture() {
    List<ClassReminderScheduler.Reminder> reminders =
        scheduler()
            .calculateReminders(
                timetable(), Arrays.asList(course(1, 1), course(2, 1), course(3, 1)), periods(), 5);

    assertEquals(3, reminders.size());
    assertEquals(LocalDate.of(2026, 12, 7), reminders.get(0).classDate);
    assertEquals(LocalDate.of(2026, 12, 8), reminders.get(1).classDate);
    assertEquals(LocalDate.of(2026, 12, 9), reminders.get(2).classDate);
  }

  @Test
  public void weekAndDayNumbersDetermineClassDate() {
    List<ClassReminderScheduler.Reminder> reminders =
        scheduler()
            .calculateReminders(timetable(), Collections.singletonList(course(5, 2)), periods(), 5);

    assertEquals(1, reminders.size());
    assertEquals(LocalDate.of(2026, 12, 18), reminders.get(0).classDate);
  }

  @Test
  public void allFutureWeeksArePreparedWithoutWaitingForPreviousReminderDelivery() {
    ScheduleDao.CourseWithMeetings course = course(3, 1);
    for (int week = 2; week <= timetable().totalWeeks; week++) {
      course.meetings.get(0).weeks.add(new MeetingWeekEntity(20L, week));
    }

    List<ClassReminderScheduler.Reminder> reminders =
        scheduler()
            .calculateReminders(timetable(), Collections.singletonList(course), periods(), 5);

    assertEquals(4, reminders.size());
    for (int index = 0; index < reminders.size(); index++) {
      assertEquals(LocalDate.of(2026, 12, 9).plusWeeks(index), reminders.get(index).classDate);
      assertEquals(
          Instant.parse("2026-12-09T08:55:00Z").plusSeconds(index * 7L * 24 * 60 * 60),
          reminders.get(index).triggerAt);
    }
  }

  @Test
  public void pastTriggerTimesAreFiltered() {
    Clock afterClassStart = Clock.fixed(Instant.parse("2026-12-09T09:00:00Z"), ZoneOffset.UTC);

    assertTrue(
        ClassReminderScheduler.calculateReminders(
                timetable(),
                Collections.singletonList(course(3, 1)),
                periods(),
                5,
                afterClassStart,
                ZoneOffset.UTC)
            .isEmpty());
  }

  @Test
  public void courseBlockOnlyUsesItsStartTimeForReminder() {
    ScheduleDao.CourseWithMeetings course = course(3, 1);
    CourseMeetingEntity meeting = course.meetings.get(0).meeting;
    meeting.mode = CourseMeetingEntity.MODE_PERIODS;
    meeting.startTime = null;
    meeting.endTime = null;
    meeting.startPeriod = 1;
    meeting.endPeriod = 2;

    Clock duringCourseBlock = Clock.fixed(Instant.parse("2026-12-09T08:30:00Z"), ZoneOffset.UTC);

    assertTrue(
        ClassReminderScheduler.calculateReminders(
                timetable(),
                Collections.singletonList(course),
                periods(),
                5,
                duringCourseBlock,
                ZoneOffset.UTC)
            .isEmpty());
  }

  @Test
  public void identityKeyPreventsPendingIntentConflationWhenRequestCodesCollide() {
    LocalDate classDate = LocalDate.of(2026, 12, 9);
    int firstRequestCode = ClassReminderScheduler.requestCode(1L, 2L, 34L, classDate);
    int collidingRequestCode = ClassReminderScheduler.requestCode(1L, 3L, 3L, classDate);

    assertEquals(firstRequestCode, collidingRequestCode);
    assertNotEquals(
        ClassReminderScheduler.identityKey(1L, 2L, 34L, classDate),
        ClassReminderScheduler.identityKey(1L, 3L, 3L, classDate));
  }

  @Test
  public void requestCodeIsStableAndDateSpecific() {
    int first = ClassReminderScheduler.requestCode(1L, 2L, 3L, LocalDate.of(2026, 12, 9));
    int same = ClassReminderScheduler.deriveRequestCode(1L, 2L, 3L, LocalDate.of(2026, 12, 9));
    int differentDate = ClassReminderScheduler.requestCode(1L, 2L, 3L, LocalDate.of(2026, 12, 10));

    assertEquals(first, same);
    assertNotEquals(first, differentDate);
  }

  @Test
  public void duplicateMeetingWeeksProduceOneReminder() {
    ScheduleDao.CourseWithMeetings course = course(3, 1);
    course.meetings.get(0).weeks.add(new MeetingWeekEntity(20L, 1));

    List<ClassReminderScheduler.Reminder> reminders =
        scheduler()
            .calculateReminders(timetable(), Collections.singletonList(course), periods(), 5);

    assertEquals(1, reminders.size());
  }

  @Test
  public void periodMeetingUsesConfiguredPeriodStartTime() {
    ScheduleDao.CourseWithMeetings course = course(3, 1);
    CourseMeetingEntity meeting = course.meetings.get(0).meeting;
    meeting.mode = CourseMeetingEntity.MODE_PERIODS;
    meeting.startTime = null;
    meeting.endTime = null;
    meeting.startPeriod = 2;
    meeting.endPeriod = 2;

    List<ClassReminderScheduler.Reminder> reminders =
        scheduler()
            .calculateReminders(timetable(), Collections.singletonList(course), periods(), 5);

    assertEquals(Instant.parse("2026-12-09T08:55:00Z"), reminders.get(0).triggerAt);
  }

  @Test
  public void periodMeetingWithInvalidEndPeriodIsSkipped() {
    ScheduleDao.CourseWithMeetings course = course(3, 1);
    CourseMeetingEntity meeting = course.meetings.get(0).meeting;
    meeting.mode = CourseMeetingEntity.MODE_PERIODS;
    meeting.startTime = null;
    meeting.endTime = null;
    meeting.startPeriod = 1;
    meeting.endPeriod = 3;

    assertTrue(
        scheduler()
            .calculateReminders(timetable(), Collections.singletonList(course), periods(), 5)
            .isEmpty());
  }

  private static ClassReminderScheduler scheduler() {
    return new ClassReminderScheduler(NOW, ZoneOffset.UTC);
  }

  private static TimetableEntity timetable() {
    return new TimetableEntity(
        1L, "Test", null, "2026-12-07", 4, 1, null, null, false, null, null, 0L, 0L);
  }

  private static List<PeriodEntity> periods() {
    return Arrays.asList(
        new PeriodEntity(1L, 1L, 1, "1", "08:00", "08:50", null, true),
        new PeriodEntity(2L, 1L, 2, "2", "09:00", "09:50", null, true));
  }

  private static ScheduleDao.CourseWithMeetings course(int dayOfWeek, int weekNumber) {
    CourseEntity entity =
        new CourseEntity(
            10L,
            1L,
            "Math",
            "#112233",
            null,
            null,
            "Course teacher",
            "Room 1",
            null,
            0L,
            0L,
            false);
    CourseMeetingEntity meeting =
        new CourseMeetingEntity(
            20L,
            entity.id,
            dayOfWeek,
            CourseMeetingEntity.MODE_CLOCK_RANGE,
            null,
            null,
            "09:00",
            "09:50",
            null,
            null,
            null);
    ScheduleDao.MeetingWithWeeks meetingWithWeeks = new ScheduleDao.MeetingWithWeeks();
    meetingWithWeeks.meeting = meeting;
    meetingWithWeeks.weeks =
        new java.util.ArrayList<>(
            Collections.singletonList(new MeetingWeekEntity(20L, weekNumber)));
    ScheduleDao.CourseWithMeetings result = new ScheduleDao.CourseWithMeetings();
    result.course = entity;
    result.meetings = Collections.singletonList(meetingWithWeeks);
    return result;
  }
}
