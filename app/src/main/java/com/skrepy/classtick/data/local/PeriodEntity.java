package com.skrepy.classtick.data.local;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.Index;
import androidx.room.PrimaryKey;

@Entity(
    tableName = "period",
    foreignKeys =
        @ForeignKey(
            entity = TimetableEntity.class,
            parentColumns = "id",
            childColumns = "timetableId",
            onDelete = ForeignKey.CASCADE),
    indices = {
      @Index(value = {"timetableId"}),
      @Index(
          value = {"timetableId", "number"},
          unique = true)
    })
public class PeriodEntity {
  @PrimaryKey(autoGenerate = true)
  public long id;

  public long timetableId;
  public int number;

  @Nullable public String label;
  @NonNull public String startTime;
  @NonNull public String endTime;
  @Nullable public String session;
  public boolean enabled;

  public PeriodEntity(
      long id,
      long timetableId,
      int number,
      @Nullable String label,
      @NonNull String startTime,
      @NonNull String endTime,
      @Nullable String session,
      boolean enabled) {
    this.id = id;
    this.timetableId = timetableId;
    this.number = number;
    this.label = label;
    this.startTime = startTime;
    this.endTime = endTime;
    this.session = session;
    this.enabled = enabled;
  }

  public boolean hasValidTimeRange() {
    return isClockTime(startTime) && isClockTime(endTime) && endTime.compareTo(startTime) > 0;
  }

  private static boolean isClockTime(String value) {
    return value != null && value.matches("(?:[01]\\d|2[0-3]):[0-5]\\d");
  }
}
