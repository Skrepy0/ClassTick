package com.skrepy.classtick.data.local;

import androidx.room.Dao;
import androidx.room.Embedded;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;
import androidx.room.Relation;
import androidx.room.Transaction;
import androidx.room.Update;
import java.util.ArrayList;
import java.util.List;

@Dao
public abstract class ScheduleDao {
  @Insert(onConflict = OnConflictStrategy.ABORT)
  public abstract long insertTimetable(TimetableEntity timetable);

  @Update
  public abstract int updateTimetable(TimetableEntity timetable);

  @Update
  public abstract int updateTimetables(List<TimetableEntity> timetables);

  @Query("SELECT * FROM timetable WHERE deletedAt IS NULL ORDER BY archived, id")
  public abstract List<TimetableEntity> findAllTimetables();

  @Query("SELECT * FROM timetable ORDER BY archived, id")
  public abstract List<TimetableEntity> findAllTimetablesForImport();

  @Insert(onConflict = OnConflictStrategy.ABORT)
  public abstract long insertPreset(TimetablePresetEntity preset);

  @Update
  public abstract int updatePreset(TimetablePresetEntity preset);

  @Query(
      "UPDATE timetable_preset SET name = :name, totalWeeks = :totalWeeks, updatedAt = :updatedAt WHERE id = :presetId")
  public abstract int updatePresetDetails(
      long presetId, String name, int totalWeeks, long updatedAt);

  @Transaction
  public int updatePresetDetailsAndTimetableWeeks(
      long presetId, String name, int totalWeeks, long updatedAt) {
    int updated = updatePresetDetails(presetId, name, totalWeeks, updatedAt);
    if (updated > 0) updateTimetableWeeksForPreset(presetId, totalWeeks, updatedAt);
    return updated;
  }

  @Query(
      "UPDATE timetable SET totalWeeks = :totalWeeks, updatedAt = :updatedAt "
          + "WHERE presetId = :presetId AND deletedAt IS NULL")
  public abstract int updateTimetableWeeksForPreset(long presetId, int totalWeeks, long updatedAt);

  @Insert(onConflict = OnConflictStrategy.ABORT)
  public abstract void insertPresetPeriods(List<TimetablePresetPeriodEntity> periods);

  @Transaction
  public long insertPresetWithPeriods(
      TimetablePresetEntity preset, List<TimetablePresetPeriodEntity> periods) {
    long presetId = insertPreset(preset);
    for (TimetablePresetPeriodEntity period : periods) {
      period.presetId = presetId;
    }
    insertPresetPeriods(periods);
    return presetId;
  }

  @Transaction
  public void updatePresetWithPeriods(
      TimetablePresetEntity preset, List<TimetablePresetPeriodEntity> periods) {
    updatePreset(preset);
    replacePresetPeriods(preset.id, periods);
  }

  @Query(
      "SELECT cm.* FROM course_meeting cm "
          + "INNER JOIN course c ON cm.courseId = c.id "
          + "INNER JOIN timetable t ON c.timetableId = t.id "
          + "WHERE t.presetId = :presetId AND cm.mode = 'PERIODS'")
  protected abstract List<CourseMeetingEntity> findPeriodMeetingsForPreset(long presetId);

  @Update
  protected abstract void updateMeetings(List<CourseMeetingEntity> meetings);

  @Transaction
  public void updatePresetWithPeriodsAndRemapMeetings(
      TimetablePresetEntity preset,
      List<TimetablePresetPeriodEntity> periods,
      List<Integer> deletedNumbers,
      int oldPeriodCount) {
    updatePreset(preset);
    updateTimetableWeeksForPreset(preset.id, preset.totalWeeks, preset.updatedAt);
    if (deletedNumbers != null && !deletedNumbers.isEmpty()) {
      List<CourseMeetingEntity> meetings = findPeriodMeetingsForPreset(preset.id);
      for (CourseMeetingEntity meeting : meetings) {
        meeting.startPeriod = remapPeriod(meeting.startPeriod, deletedNumbers, oldPeriodCount);
        meeting.endPeriod = remapPeriod(meeting.endPeriod, deletedNumbers, oldPeriodCount);
      }
      if (!meetings.isEmpty()) updateMeetings(meetings);
    }
    replacePresetPeriods(preset.id, periods);
  }

  static Integer remapPeriod(Integer period, List<Integer> deletedNumbers, int oldPeriodCount) {
    if (period == null || period <= 0 || deletedNumbers.isEmpty()) return period;
    if (!deletedNumbers.contains(period))
      return period - countDeletedBefore(deletedNumbers, period);
    for (int next = period + 1; next <= oldPeriodCount; next++) {
      if (!deletedNumbers.contains(next)) {
        return next - countDeletedBefore(deletedNumbers, next);
      }
    }
    for (int previous = period - 1; previous > 0; previous--) {
      if (!deletedNumbers.contains(previous)) {
        return previous - countDeletedBefore(deletedNumbers, previous);
      }
    }
    return 1;
  }

  private static int countDeletedBefore(List<Integer> deletedNumbers, int period) {
    int count = 0;
    for (Integer deleted : deletedNumbers) {
      if (deleted < period) count++;
    }
    return count;
  }

  @Query("SELECT * FROM timetable_preset ORDER BY builtIn DESC, name COLLATE NOCASE")
  public abstract List<TimetablePresetEntity> findAllPresets();

  @Query("SELECT * FROM timetable_preset WHERE id = :presetId")
  public abstract TimetablePresetEntity findPresetById(long presetId);

  @Query("SELECT * FROM timetable_preset WHERE builtIn = 1 LIMIT 1")
  public abstract TimetablePresetEntity findBuiltInPreset();

  @Query("SELECT * FROM timetable_preset_period WHERE presetId = :presetId ORDER BY number")
  public abstract List<TimetablePresetPeriodEntity> findPresetPeriods(long presetId);

  @Query("SELECT COUNT(*) FROM timetable WHERE presetId = :presetId AND deletedAt IS NULL")
  public abstract int countTimetablesUsingPreset(long presetId);

  @Query(
      "SELECT COUNT(*) FROM course_meeting cm "
          + "INNER JOIN course c ON cm.courseId = c.id "
          + "WHERE c.timetableId = :timetableId AND cm.mode = 'PERIODS' "
          + "AND (cm.startPeriod > :periodCount OR cm.endPeriod > :periodCount)")
  public abstract int countPeriodMeetingsOutsidePreset(long timetableId, int periodCount);

  @Query(
      "SELECT COUNT(*) FROM meeting_week mw "
          + "INNER JOIN course_meeting cm ON mw.meetingId = cm.id "
          + "INNER JOIN course c ON cm.courseId = c.id "
          + "WHERE c.timetableId = :timetableId AND mw.weekNumber > :totalWeeks")
  public abstract int countMeetingWeeksOutsideTotalWeeks(long timetableId, int totalWeeks);

  @Query(
      "SELECT MAX(mw.weekNumber) FROM meeting_week mw "
          + "INNER JOIN course_meeting cm ON mw.meetingId = cm.id "
          + "INNER JOIN course c ON cm.courseId = c.id "
          + "INNER JOIN timetable t ON c.timetableId = t.id "
          + "WHERE t.presetId = :presetId")
  public abstract Integer findMaxMeetingWeekForPreset(long presetId);

  @Query("DELETE FROM timetable_preset_period WHERE presetId IN (:presetIds)")
  protected abstract int deletePresetPeriodsByIds(List<Long> presetIds);

  @Query("DELETE FROM timetable_preset WHERE id IN (:presetIds)")
  protected abstract int deletePresetsByIds(List<Long> presetIds);

  @Transaction
  public void deletePresetsWithPeriods(List<Long> presetIds) {
    deletePresetPeriodsByIds(presetIds);
    deletePresetsByIds(presetIds);
  }

  @Query("DELETE FROM timetable_preset_period WHERE presetId = :presetId")
  protected abstract int deletePresetPeriods(long presetId);

  @Transaction
  public void replacePresetPeriods(long presetId, List<TimetablePresetPeriodEntity> periods) {
    deletePresetPeriods(presetId);
    if (periods != null && !periods.isEmpty()) {
      insertPresetPeriods(periods);
    }
  }

  @Query(
      "UPDATE timetable SET presetId = :presetId, updatedAt = :updatedAt WHERE id = :timetableId")
  public abstract int bindTimetableToPreset(long timetableId, long presetId, long updatedAt);

  @Insert(onConflict = OnConflictStrategy.ABORT)
  protected abstract long insertPeriodInternal(PeriodEntity period);

  @Insert(onConflict = OnConflictStrategy.ABORT)
  protected abstract void insertPeriodsInternal(List<PeriodEntity> periods);

  public final long insertPeriod(PeriodEntity period) {
    if (period == null || period.number <= 0 || !period.hasValidTimeRange()) {
      throw new IllegalArgumentException("Invalid period");
    }
    return insertPeriodInternal(period);
  }

  @Insert(onConflict = OnConflictStrategy.ABORT)
  protected abstract long insertCourseInternal(CourseEntity course);

  public final long insertCourse(CourseEntity course) {
    if (course == null
        || course.name == null
        || course.name.trim().isEmpty()
        || !course.hasValidColor()) {
      throw new IllegalArgumentException("Invalid course");
    }
    return insertCourseInternal(course);
  }

  @Insert(onConflict = OnConflictStrategy.ABORT)
  protected abstract void insertMeetingsInternal(List<CourseMeetingEntity> meetings);

  @Insert(onConflict = OnConflictStrategy.ABORT)
  protected abstract long insertMeetingInternal(CourseMeetingEntity meeting);

  @Update
  protected abstract int updateCourseInternal(CourseEntity course);

  @Query("SELECT id FROM course_meeting WHERE courseId = :courseId")
  protected abstract List<Long> findMeetingIdsForCourse(long courseId);

  @Query("DELETE FROM meeting_week WHERE meetingId IN (:meetingIds)")
  protected abstract int deleteMeetingWeeks(List<Long> meetingIds);

  @Query("DELETE FROM course_meeting WHERE courseId = :courseId")
  protected abstract int deleteMeetingsForCourse(long courseId);

  @Query("DELETE FROM course WHERE id = :courseId")
  public abstract int deleteCourse(long courseId);

  @Transaction
  public long saveCourse(
      CourseEntity course, List<CourseMeetingEntity> meetings, List<List<Integer>> meetingWeeks) {
    if (course == null
        || course.name == null
        || course.name.trim().isEmpty()
        || !course.hasValidColor()
        || meetings == null
        || meetings.isEmpty()
        || meetingWeeks == null
        || meetingWeeks.size() != meetings.size()) {
      throw new IllegalArgumentException("Invalid course");
    }
    for (int index = 0; index < meetings.size(); index++) {
      if (meetings.get(index) == null
          || !meetings.get(index).hasValidSchedule()
          || meetingWeeks.get(index) == null
          || meetingWeeks.get(index).isEmpty()) {
        throw new IllegalArgumentException("Invalid course meeting");
      }
      for (Integer week : meetingWeeks.get(index)) {
        if (week == null || week <= 0) throw new IllegalArgumentException("Invalid meeting week");
      }
    }
    if (course.id == 0L) {
      course.id = insertCourseInternal(course);
    } else {
      if (updateCourseInternal(course) == 0) throw new IllegalArgumentException("Unknown course");
      List<Long> oldMeetingIds = findMeetingIdsForCourse(course.id);
      if (!oldMeetingIds.isEmpty()) deleteMeetingWeeks(oldMeetingIds);
      deleteMeetingsForCourse(course.id);
    }
    for (int index = 0; index < meetings.size(); index++) {
      CourseMeetingEntity meeting = meetings.get(index);
      meeting.courseId = course.id;
      long meetingId = insertMeetingInternal(meeting);
      List<MeetingWeekEntity> weeks = new java.util.ArrayList<>();
      for (Integer week : meetingWeeks.get(index))
        weeks.add(new MeetingWeekEntity(meetingId, week));
      insertMeetingWeeksInternal(weeks);
    }
    return course.id;
  }

  public final void insertMeetings(List<CourseMeetingEntity> meetings) {
    if (meetings == null
        || meetings.stream().anyMatch(meeting -> meeting == null || !meeting.hasValidSchedule())) {
      throw new IllegalArgumentException("Invalid meeting");
    }
    insertMeetingsInternal(meetings);
  }

  @Insert(onConflict = OnConflictStrategy.ABORT)
  protected abstract void insertMeetingWeeksInternal(List<MeetingWeekEntity> weeks);

  public final void insertMeetingWeeks(List<MeetingWeekEntity> weeks) {
    if (weeks == null || weeks.stream().anyMatch(week -> week == null || week.weekNumber <= 0)) {
      throw new IllegalArgumentException("Invalid meeting week");
    }
    insertMeetingWeeksInternal(weeks);
  }

  @Transaction
  public long importTimetable(
      TimetableEntity timetable,
      List<CourseEntity> courses,
      List<List<CourseMeetingEntity>> meetingsByCourse,
      List<List<List<Integer>>> weeksByCourse) {
    return importTimetable(timetable, new ArrayList<>(), courses, meetingsByCourse, weeksByCourse);
  }

  @Transaction
  public long importTimetableBundle(
      TimetablePresetEntity preset,
      List<TimetablePresetPeriodEntity> presetPeriods,
      TimetableEntity timetable,
      List<PeriodEntity> periods,
      List<CourseEntity> courses,
      List<List<CourseMeetingEntity>> meetingsByCourse,
      List<List<List<Integer>>> weeksByCourse) {
    validateImportedBundle(
        preset, presetPeriods, timetable, periods, courses, meetingsByCourse, weeksByCourse);
    long presetId = insertPreset(preset);
    for (TimetablePresetPeriodEntity period : presetPeriods) period.presetId = presetId;
    insertPresetPeriods(presetPeriods);
    timetable.presetId = presetId;
    long timetableId = insertTimetable(timetable);
    for (PeriodEntity period : periods) period.timetableId = timetableId;
    if (!periods.isEmpty()) insertPeriodsInternal(periods);
    for (int courseIndex = 0; courseIndex < courses.size(); courseIndex++) {
      CourseEntity course = courses.get(courseIndex);
      List<CourseMeetingEntity> meetings = meetingsByCourse.get(courseIndex);
      List<List<Integer>> meetingWeeks = weeksByCourse.get(courseIndex);
      course.timetableId = timetableId;
      long courseId = insertCourseInternal(course);
      for (int meetingIndex = 0; meetingIndex < meetings.size(); meetingIndex++) {
        CourseMeetingEntity meeting = meetings.get(meetingIndex);
        List<Integer> weeks = meetingWeeks.get(meetingIndex);
        meeting.courseId = courseId;
        long meetingId = insertMeetingInternal(meeting);
        List<MeetingWeekEntity> weekEntities = new ArrayList<>();
        for (Integer week : weeks) weekEntities.add(new MeetingWeekEntity(meetingId, week));
        insertMeetingWeeksInternal(weekEntities);
      }
    }
    return timetableId;
  }

  static void validateImportedBundle(
      TimetablePresetEntity preset,
      List<TimetablePresetPeriodEntity> presetPeriods,
      TimetableEntity timetable,
      List<PeriodEntity> periods,
      List<CourseEntity> courses,
      List<List<CourseMeetingEntity>> meetingsByCourse,
      List<List<List<Integer>>> weeksByCourse) {
    if (preset == null
        || preset.name == null
        || preset.name.trim().isEmpty()
        || preset.totalWeeks <= 0
        || preset.builtIn
        || presetPeriods == null
        || presetPeriods.isEmpty()
        || timetable == null
        || timetable.totalWeeks != preset.totalWeeks
        || periods == null
        || periods.size() != presetPeriods.size()) {
      throw new IllegalArgumentException("Invalid timetable import bundle");
    }
    for (int index = 0; index < presetPeriods.size(); index++) {
      TimetablePresetPeriodEntity period = presetPeriods.get(index);
      if (period == null || period.number != index + 1 || !period.hasValidTimeRange()) {
        throw new IllegalArgumentException("Invalid timetable import preset period");
      }
    }
    validateImportedTimetable(timetable, periods, courses, meetingsByCourse, weeksByCourse);
  }

  static void validateImportedTimetable(
      TimetableEntity timetable,
      List<PeriodEntity> periods,
      List<CourseEntity> courses,
      List<List<CourseMeetingEntity>> meetingsByCourse,
      List<List<List<Integer>>> weeksByCourse) {
    if (timetable == null
        || timetable.name == null
        || timetable.name.trim().isEmpty()
        || timetable.totalWeeks <= 0
        || timetable.weekStartDay < 1
        || timetable.weekStartDay > 7
        || periods == null
        || courses == null
        || meetingsByCourse == null
        || weeksByCourse == null
        || courses.size() != meetingsByCourse.size()
        || courses.size() != weeksByCourse.size()) {
      throw new IllegalArgumentException("Invalid timetable import");
    }
    for (int index = 0; index < periods.size(); index++) {
      PeriodEntity period = periods.get(index);
      if (period == null || period.number != index + 1 || !period.hasValidTimeRange()) {
        throw new IllegalArgumentException("Invalid timetable import period");
      }
    }
    for (int courseIndex = 0; courseIndex < courses.size(); courseIndex++) {
      CourseEntity course = courses.get(courseIndex);
      List<CourseMeetingEntity> meetings = meetingsByCourse.get(courseIndex);
      List<List<Integer>> meetingWeeks = weeksByCourse.get(courseIndex);
      validateImportedCourse(course);
      if (meetings == null
          || meetingWeeks == null
          || meetings.isEmpty()
          || meetings.size() != meetingWeeks.size()) {
        throw new IllegalArgumentException("Invalid timetable import course");
      }
      for (int meetingIndex = 0; meetingIndex < meetings.size(); meetingIndex++) {
        validateImportedMeeting(meetings.get(meetingIndex));
        List<Integer> weeks = meetingWeeks.get(meetingIndex);
        if (weeks == null || weeks.isEmpty()) {
          throw new IllegalArgumentException("Invalid timetable import meeting");
        }
        for (Integer week : weeks) validateImportedWeek(week, timetable.totalWeeks);
      }
    }
  }

  static void validateImportedCourse(CourseEntity course) {
    if (course == null
        || course.name == null
        || course.name.trim().isEmpty()
        || course.name.trim().length() > 120
        || !course.hasValidColor()) {
      throw new IllegalArgumentException("Invalid timetable import course");
    }
  }

  static void validateImportedMeeting(CourseMeetingEntity meeting) {
    if (meeting == null || !meeting.hasValidSchedule()) {
      throw new IllegalArgumentException("Invalid timetable import meeting");
    }
  }

  private static void validateImportedWeek(Integer week, int totalWeeks) {
    if (week == null || week <= 0 || week > totalWeeks) {
      throw new IllegalArgumentException("Invalid meeting week");
    }
  }

  @Transaction
  public long importTimetable(
      TimetableEntity timetable,
      List<PeriodEntity> periods,
      List<CourseEntity> courses,
      List<List<CourseMeetingEntity>> meetingsByCourse,
      List<List<List<Integer>>> weeksByCourse) {
    validateImportedTimetable(timetable, periods, courses, meetingsByCourse, weeksByCourse);

    long timetableId = insertTimetable(timetable);
    for (PeriodEntity period : periods) period.timetableId = timetableId;
    if (!periods.isEmpty()) insertPeriodsInternal(periods);
    for (int courseIndex = 0; courseIndex < courses.size(); courseIndex++) {
      CourseEntity course = courses.get(courseIndex);
      List<CourseMeetingEntity> meetings = meetingsByCourse.get(courseIndex);
      List<List<Integer>> meetingWeeks = weeksByCourse.get(courseIndex);
      course.timetableId = timetableId;
      long courseId = insertCourseInternal(course);
      for (int meetingIndex = 0; meetingIndex < meetings.size(); meetingIndex++) {
        CourseMeetingEntity meeting = meetings.get(meetingIndex);
        List<Integer> weeks = meetingWeeks.get(meetingIndex);
        meeting.courseId = courseId;
        long meetingId = insertMeetingInternal(meeting);
        List<MeetingWeekEntity> weekEntities = new ArrayList<>();
        for (Integer week : weeks) weekEntities.add(new MeetingWeekEntity(meetingId, week));
        insertMeetingWeeksInternal(weekEntities);
      }
    }
    return timetableId;
  }

  @Transaction
  @Query("SELECT * FROM course WHERE id = :courseId")
  public abstract CourseWithMeetings findCourseWithMeetings(long courseId);

  @Query("SELECT * FROM timetable WHERE id = :timetableId")
  public abstract TimetableEntity findTimetableById(long timetableId);

  @Query(
      "SELECT * FROM timetable "
          + "WHERE deletedAt IS NULL AND archived = 0 "
          + "ORDER BY id LIMIT 1")
  public abstract TimetableEntity findFirstAvailableTimetable();

  @Query("SELECT * FROM course WHERE timetableId = :timetableId ORDER BY id")
  public abstract List<CourseEntity> findCoursesForTimetable(long timetableId);

  @Transaction
  @Query("SELECT * FROM course " + "WHERE timetableId = :timetableId AND archived = 0 ORDER BY id")
  public abstract List<CourseWithMeetings> findCoursesWithMeetingsForTimetable(long timetableId);

  @Query("SELECT * FROM period WHERE timetableId = :timetableId ORDER BY number")
  public abstract List<PeriodEntity> findPeriodsForTimetable(long timetableId);

  @Query("SELECT * FROM timetable WHERE deletedAt IS NOT NULL ORDER BY deletedAt DESC")
  public abstract List<TimetableEntity> findRecycleBinTimetables();

  @Query(
      "SELECT * FROM timetable "
          + "WHERE deletedAt IS NOT NULL AND purgeAt IS NOT NULL AND purgeAt > :now "
          + "ORDER BY deletedAt DESC")
  public abstract List<TimetableEntity> findRecycleBinTimetables(long now);

  @Query(
      "SELECT id FROM timetable "
          + "WHERE deletedAt IS NOT NULL AND purgeAt IS NOT NULL AND purgeAt <= :now")
  protected abstract List<Long> findDueTimetableIds(long now);

  @Query("DELETE FROM timetable WHERE id IN (:ids)")
  protected abstract int deleteTimetablesByIds(List<Long> ids);

  @Transaction
  public int purgeDueTimetables(long now) {
    List<Long> ids = findDueTimetableIds(now);
    return ids.isEmpty() ? 0 : deleteTimetablesByIds(ids);
  }

  public static class CourseWithMeetings {
    @Embedded public CourseEntity course;

    @Relation(entity = CourseMeetingEntity.class, parentColumn = "id", entityColumn = "courseId")
    public List<MeetingWithWeeks> meetings;
  }

  public static class MeetingWithWeeks {
    @Embedded public CourseMeetingEntity meeting;

    @Relation(entity = MeetingWeekEntity.class, parentColumn = "id", entityColumn = "meetingId")
    public List<MeetingWeekEntity> weeks;
  }
}
