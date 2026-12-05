package com.skrepy.classtick.data.local;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.Index;
import androidx.room.PrimaryKey;

@Entity(
    tableName = "timetable_preset_period",
    foreignKeys =
        @ForeignKey(
            entity = TimetablePresetEntity.class,
            parentColumns = "id",
            childColumns = "presetId",
            onDelete = ForeignKey.CASCADE),
    indices = {
      @Index(value = {"presetId"}),
      @Index(
          value = {"presetId", "number"},
          unique = true)
    })
public class TimetablePresetPeriodEntity {
  @PrimaryKey(autoGenerate = true)
  public long id;

  public long presetId;
  public int number;
  @NonNull public String startTime;
  @NonNull public String endTime;

  public TimetablePresetPeriodEntity(
      long id, long presetId, int number, @NonNull String startTime, @NonNull String endTime) {
    this.id = id;
    this.presetId = presetId;
    this.number = number;
    this.startTime = startTime;
    this.endTime = endTime;
  }

  public boolean hasValidTimeRange() {
    return isClockTime(startTime) && isClockTime(endTime) && endTime.compareTo(startTime) > 0;
  }

  private static boolean isClockTime(String value) {
    return value != null && value.matches("(?:[01]\\d|2[0-3]):[0-5]\\d");
  }
}
