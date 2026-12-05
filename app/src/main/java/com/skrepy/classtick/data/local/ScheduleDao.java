package com.skrepy.classtick.data.local;

import androidx.room.Dao;
import androidx.room.Embedded;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;
import androidx.room.Relation;
import androidx.room.Update;
import androidx.room.Transaction;
import java.util.List;

@Dao
public abstract class ScheduleDao {
  @Insert(onConflict = OnConflictStrategy.ABORT)
  public abstract long insertTimetable(TimetableEntity timetable);

  @Insert(onConflict = OnConflictStrategy.ABORT)
  public abstract long insertPreset(TimetablePresetEntity preset);

  @Update
  public abstract int updatePreset(TimetablePresetEntity preset);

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

  static Integer remapPeriod(
      Integer period, List<Integer> deletedNumbers, int oldPeriodCount) {
    if (period == null || period <= 0 || deletedNumbers.isEmpty()) return period;
    if (!deletedNumbers.contains(period)) return period - countDeletedBefore(deletedNumbers, period);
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

  @Query("SELECT COUNT(*) FROM timetable WHERE presetId = :presetId")
  public abstract int countTimetablesUsingPreset(long presetId);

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

  @Query("UPDATE timetable SET presetId = :presetId, updatedAt = :updatedAt WHERE id = :timetableId")
  public abstract int bindTimetableToPreset(long timetableId, long presetId, long updatedAt);

  @Insert(onConflict = OnConflictStrategy.ABORT)
  protected abstract long insertPeriodInternal(PeriodEntity period);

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
