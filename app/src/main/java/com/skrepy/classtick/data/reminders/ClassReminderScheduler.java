package com.skrepy.classtick.data.reminders;

import androidx.annotation.Nullable;
import com.skrepy.classtick.data.local.CourseMeetingEntity;
import com.skrepy.classtick.data.local.PeriodEntity;
import com.skrepy.classtick.data.local.ScheduleDao;
import com.skrepy.classtick.data.local.TimetableEntity;
import com.skrepy.classtick.data.preferences.SchedulePreferences;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/** Computes future class reminders from an already-loaded timetable snapshot. */
public final class ClassReminderScheduler {
  public static final class Reminder {
    public final int requestCode;
    public final String identityKey;
    public final long timetableId;
    public final long courseId;
    public final long meetingId;
    public final LocalDate classDate;
    public final LocalDateTime classStart;
    public final Instant triggerAt;
    public final String courseName;
    @Nullable public final String teacher;
    @Nullable public final String location;

    private Reminder(
        int requestCode,
        String identityKey,
        long timetableId,
        long courseId,
        long meetingId,
        LocalDate classDate,
        LocalDateTime classStart,
        Instant triggerAt,
        String courseName,
        @Nullable String teacher,
        @Nullable String location) {
      this.requestCode = requestCode;
      this.identityKey = identityKey;
      this.timetableId = timetableId;
      this.courseId = courseId;
      this.meetingId = meetingId;
      this.classDate = classDate;
      this.classStart = classStart;
      this.triggerAt = triggerAt;
      this.courseName = courseName;
      this.teacher = teacher;
      this.location = location;
    }

    public int getRequestCode() {
      return requestCode;
    }

    public String getIdentityKey() {
      return identityKey;
    }

    public long getTimetableId() {
      return timetableId;
    }

    public long getCourseId() {
      return courseId;
    }

    public long getMeetingId() {
      return meetingId;
    }

    public LocalDate getClassDate() {
      return classDate;
    }

    public LocalDateTime getClassStart() {
      return classStart;
    }

    public Instant getTriggerAt() {
      return triggerAt;
    }

    public String getCourseName() {
      return courseName;
    }

    @Nullable
    public String getTeacher() {
      return teacher;
    }

    @Nullable
    public String getLocation() {
      return location;
    }
  }

  private final Clock clock;
  private final ZoneId zoneId;

  public ClassReminderScheduler() {
    this(Clock.systemDefaultZone(), ZoneId.systemDefault());
  }

  public ClassReminderScheduler(Clock clock, ZoneId zoneId) {
    this.clock = Objects.requireNonNull(clock, "clock");
    this.zoneId = Objects.requireNonNull(zoneId, "zoneId");
  }

  public List<Reminder> calculateReminders(
      @Nullable TimetableEntity timetable,
      @Nullable List<ScheduleDao.CourseWithMeetings> courses,
      @Nullable List<PeriodEntity> periods,
      int leadMinutes) {
    return calculateReminders(timetable, courses, periods, leadMinutes, clock, zoneId);
  }

  public List<Reminder> computeReminders(
      @Nullable TimetableEntity timetable,
      @Nullable List<ScheduleDao.CourseWithMeetings> courses,
      @Nullable List<PeriodEntity> periods,
      int leadMinutes) {
    return calculateReminders(timetable, courses, periods, leadMinutes);
  }

  public static List<Reminder> calculateReminders(
      @Nullable TimetableEntity timetable,
      @Nullable List<ScheduleDao.CourseWithMeetings> courses,
      @Nullable List<PeriodEntity> periods,
      int leadMinutes,
      Clock clock,
      ZoneId zoneId) {
    int normalizedLeadMinutes = normalizeLeadMinutes(leadMinutes);
    if (normalizedLeadMinutes == 0
        || timetable == null
        || courses == null
        || courses.isEmpty()
        || timetable.totalWeeks <= 0
        || timetable.startDate == null
        || clock == null
        || zoneId == null) {
      return Collections.emptyList();
    }

    LocalDate timetableStart;
    try {
      timetableStart = LocalDate.parse(timetable.startDate);
    } catch (DateTimeParseException error) {
      return Collections.emptyList();
    }

    Instant now = clock.instant();
    // Include classes from today onward. The trigger-time check below still
    // removes reminders whose lead time has already elapsed.
    LocalDate earliestClassDate = now.atZone(zoneId).toLocalDate();
    Map<Integer, PeriodEntity> periodsByNumber = indexPeriods(periods);
    Map<String, Reminder> remindersByArrangement = new LinkedHashMap<>();
    for (ScheduleDao.CourseWithMeetings courseWithMeetings : courses) {
      if (courseWithMeetings == null
          || courseWithMeetings.course == null
          || courseWithMeetings.course.name == null
          || courseWithMeetings.meetings == null) {
        continue;
      }
      for (ScheduleDao.MeetingWithWeeks meetingWithWeeks : courseWithMeetings.meetings) {
        if (meetingWithWeeks == null
            || meetingWithWeeks.meeting == null
            || meetingWithWeeks.weeks == null) {
          continue;
        }
        CourseMeetingEntity meeting = meetingWithWeeks.meeting;
        if (!meeting.hasValidSchedule()) {
          continue;
        }
        LocalTime startTime = startTime(meeting, periodsByNumber);
        if (startTime == null) {
          continue;
        }
        Set<Integer> weekNumbers = new HashSet<>();
        meetingWithWeeks.weeks.forEach(
            week -> {
              if (week != null) weekNumbers.add(week.weekNumber);
            });
        for (Integer weekNumber : weekNumbers) {
          if (weekNumber == null || weekNumber < 1 || weekNumber > timetable.totalWeeks) {
            continue;
          }
          LocalDate classDate = classDate(timetable, timetableStart, weekNumber, meeting.dayOfWeek);
          if (classDate == null || classDate.isBefore(earliestClassDate)) {
            continue;
          }
          LocalDateTime classStart = LocalDateTime.of(classDate, startTime);
          // Subtract elapsed minutes, even when the local clock skips or repeats an hour.
          Instant triggerAt =
              classStart.atZone(zoneId).minusMinutes(normalizedLeadMinutes).toInstant();
          if (!triggerAt.isAfter(now)) {
            continue;
          }
          long courseId = courseWithMeetings.course.id;
          long meetingId = meeting.id;
          String arrangementKey = identityKey(timetable.id, courseId, meetingId, classDate);
          if (remindersByArrangement.containsKey(arrangementKey)) {
            continue;
          }
          remindersByArrangement.put(
              arrangementKey,
              new Reminder(
                  requestCode(timetable.id, courseId, meetingId, classDate),
                  arrangementKey,
                  timetable.id,
                  courseId,
                  meetingId,
                  classDate,
                  classStart,
                  triggerAt,
                  courseWithMeetings.course.name,
                  meeting.teacher != null
                      ? meeting.teacher
                      : courseWithMeetings.course.defaultTeacher,
                  meeting.location != null
                      ? meeting.location
                      : courseWithMeetings.course.defaultLocation));
        }
      }
    }
    return Collections.unmodifiableList(new ArrayList<>(remindersByArrangement.values()));
  }

  public static String identityKey(
      long timetableId, long courseId, long meetingId, LocalDate classDate) {
    Objects.requireNonNull(classDate, "classDate");
    return "class-reminder:" + timetableId + ":" + courseId + ":" + meetingId + ":" + classDate;
  }

  public static int requestCode(
      long timetableId, long courseId, long meetingId, LocalDate classDate) {
    Objects.requireNonNull(classDate, "classDate");
    int hash = 17;
    hash = 31 * hash + Long.hashCode(timetableId);
    hash = 31 * hash + Long.hashCode(courseId);
    hash = 31 * hash + Long.hashCode(meetingId);
    hash = 31 * hash + classDate.hashCode();
    return hash & Integer.MAX_VALUE;
  }

  public static int deriveRequestCode(
      long timetableId, long courseId, long meetingId, LocalDate classDate) {
    return requestCode(timetableId, courseId, meetingId, classDate);
  }

  private static int normalizeLeadMinutes(int minutes) {
    return SchedulePreferences.normalizeClassReminderMinutes(minutes);
  }

  private static Map<Integer, PeriodEntity> indexPeriods(@Nullable List<PeriodEntity> periods) {
    Map<Integer, PeriodEntity> result = new HashMap<>();
    if (periods == null) {
      return result;
    }
    for (PeriodEntity period : periods) {
      if (period != null && period.number > 0 && period.hasValidTimeRange()) {
        result.put(period.number, period);
      }
    }
    return result;
  }

  @Nullable
  private static LocalTime startTime(
      CourseMeetingEntity meeting, Map<Integer, PeriodEntity> periodsByNumber) {
    if (CourseMeetingEntity.MODE_CLOCK_RANGE.equals(meeting.mode)) {
      try {
        return LocalTime.parse(meeting.startTime);
      } catch (DateTimeParseException | NullPointerException error) {
        return null;
      }
    }
    PeriodEntity startPeriod =
        meeting.startPeriod == null ? null : periodsByNumber.get(meeting.startPeriod);
    PeriodEntity endPeriod =
        meeting.endPeriod == null ? null : periodsByNumber.get(meeting.endPeriod);
    if (startPeriod == null || endPeriod == null) {
      return null;
    }
    try {
      return LocalTime.parse(startPeriod.startTime);
    } catch (DateTimeParseException | NullPointerException error) {
      return null;
    }
  }

  @Nullable
  private static LocalDate classDate(
      TimetableEntity timetable, LocalDate timetableStart, int weekNumber, int dayOfWeek) {
    if (dayOfWeek < 1
        || dayOfWeek > 7
        || timetable.weekStartDay < 1
        || timetable.weekStartDay > 7) {
      return null;
    }
    long dayOffset = Math.floorMod(dayOfWeek - timetable.weekStartDay, 7);
    return timetableStart.plusWeeks(weekNumber - 1L).plusDays(dayOffset);
  }
}
