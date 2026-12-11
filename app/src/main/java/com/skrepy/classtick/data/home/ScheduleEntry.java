package com.skrepy.classtick.data.home;

import androidx.annotation.Nullable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class ScheduleEntry {
  public final long courseId;
  public final String courseName;
  public final String color;
  @Nullable public final String category;
  @Nullable public final String teacher;
  @Nullable public final String location;
  @Nullable public final String remarks;
  public final int weekNumber;
  public final List<Integer> weekNumbers;
  public final int dayOfWeek;
  public final String timeMode;
  @Nullable public final Integer startPeriod;
  @Nullable public final Integer endPeriod;
  @Nullable public final String startTime;
  @Nullable public final String endTime;
  @Nullable public final String periodLabel;
  @Nullable public final String displayTime;

  public ScheduleEntry(
      long courseId,
      String courseName,
      String color,
      @Nullable String teacher,
      @Nullable String location,
      @Nullable String remarks,
      int weekNumber,
      int dayOfWeek,
      String timeMode,
      @Nullable Integer startPeriod,
      @Nullable Integer endPeriod,
      @Nullable String startTime,
      @Nullable String endTime,
      @Nullable String periodLabel,
      @Nullable String displayTime) {
    this(
        courseId,
        courseName,
        color,
        null,
        teacher,
        location,
        remarks,
        weekNumber,
        dayOfWeek,
        timeMode,
        startPeriod,
        endPeriod,
        startTime,
        endTime,
        periodLabel,
        displayTime,
        Collections.emptyList());
  }

  public ScheduleEntry(
      long courseId,
      String courseName,
      String color,
      @Nullable String category,
      @Nullable String teacher,
      @Nullable String location,
      @Nullable String remarks,
      int weekNumber,
      int dayOfWeek,
      String timeMode,
      @Nullable Integer startPeriod,
      @Nullable Integer endPeriod,
      @Nullable String startTime,
      @Nullable String endTime,
      @Nullable String periodLabel,
      @Nullable String displayTime) {
    this(
        courseId,
        courseName,
        color,
        category,
        teacher,
        location,
        remarks,
        weekNumber,
        dayOfWeek,
        timeMode,
        startPeriod,
        endPeriod,
        startTime,
        endTime,
        periodLabel,
        displayTime,
        Collections.emptyList());
  }

  public ScheduleEntry(
      long courseId,
      String courseName,
      String color,
      @Nullable String category,
      @Nullable String teacher,
      @Nullable String location,
      @Nullable String remarks,
      int weekNumber,
      int dayOfWeek,
      String timeMode,
      @Nullable Integer startPeriod,
      @Nullable Integer endPeriod,
      @Nullable String startTime,
      @Nullable String endTime,
      @Nullable String periodLabel,
      @Nullable String displayTime,
      @Nullable List<Integer> weekNumbers) {
    this.courseId = courseId;
    this.courseName = courseName;
    this.color = color;
    this.category = category;
    this.teacher = teacher;
    this.location = location;
    this.remarks = remarks;
    this.weekNumber = weekNumber;
    List<Integer> normalizedWeeks = new ArrayList<>();
    if (weekNumbers != null) {
      for (Integer value : weekNumbers) {
        if (value != null && value > 0 && !normalizedWeeks.contains(value)) {
          normalizedWeeks.add(value);
        }
      }
    }
    Collections.sort(normalizedWeeks);
    this.weekNumbers = Collections.unmodifiableList(normalizedWeeks);
    this.dayOfWeek = dayOfWeek;
    this.timeMode = timeMode;
    this.startPeriod = startPeriod;
    this.endPeriod = endPeriod;
    this.startTime = startTime;
    this.endTime = endTime;
    this.periodLabel = periodLabel;
    this.displayTime = displayTime;
  }
}
