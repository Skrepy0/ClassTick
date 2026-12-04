package com.skrepy.classtick.data.local;

import androidx.annotation.Nullable;
import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.Index;
import androidx.room.PrimaryKey;

@Entity(
    tableName = "course_meeting",
    foreignKeys =
        @ForeignKey(
            entity = CourseEntity.class,
            parentColumns = "id",
            childColumns = "courseId",
            onDelete = ForeignKey.CASCADE),
    indices = {@Index(value = {"courseId"})})
public class CourseMeetingEntity {
  public static final String MODE_PERIODS = "PERIODS";
  public static final String MODE_CLOCK_RANGE = "CLOCK_RANGE";

  @PrimaryKey(autoGenerate = true)
  public long id;

  public long courseId;
  public int dayOfWeek;
  public String mode;
  @Nullable public Integer startPeriod;
  @Nullable public Integer endPeriod;
  @Nullable public String startTime;
  @Nullable public String endTime;
  @Nullable public String teacher;
  @Nullable public String location;
  @Nullable public String remarks;

  public CourseMeetingEntity(
      long id,
      long courseId,
      int dayOfWeek,
      String mode,
      @Nullable Integer startPeriod,
      @Nullable Integer endPeriod,
      @Nullable String startTime,
      @Nullable String endTime,
      @Nullable String teacher,
      @Nullable String location,
      @Nullable String remarks) {
    this.id = id;
    this.courseId = courseId;
    this.dayOfWeek = dayOfWeek;
    this.mode = mode;
    this.startPeriod = startPeriod;
    this.endPeriod = endPeriod;
    this.startTime = startTime;
    this.endTime = endTime;
    this.teacher = teacher;
    this.location = location;
    this.remarks = remarks;
  }

  public boolean hasValidSchedule() {
    if (dayOfWeek < 1 || dayOfWeek > 7) {
      return false;
    }
    if (MODE_PERIODS.equals(mode)) {
      return startPeriod != null
          && endPeriod != null
          && startPeriod > 0
          && endPeriod >= startPeriod
          && startTime == null
          && endTime == null;
    }
    if (MODE_CLOCK_RANGE.equals(mode)) {
      return startPeriod == null
          && endPeriod == null
          && isClockTime(startTime)
          && isClockTime(endTime)
          && toMinutes(endTime) > toMinutes(startTime);
    }
    return false;
  }

  private static boolean isClockTime(String value) {
    return value != null && value.matches("(?:[01]\\d|2[0-3]):[0-5]\\d");
  }

  private static int toMinutes(String value) {
    return Integer.parseInt(value.substring(0, 2)) * 60 + Integer.parseInt(value.substring(3, 5));
  }
}
