package com.skrepy.classtick.data.local;

import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.Index;

@Entity(
    tableName = "meeting_week",
    primaryKeys = {"meetingId", "weekNumber"},
    foreignKeys =
        @ForeignKey(
            entity = CourseMeetingEntity.class,
            parentColumns = "id",
            childColumns = "meetingId",
            onDelete = ForeignKey.CASCADE),
    indices = {@Index(value = {"meetingId"})})
public class MeetingWeekEntity {
  public long meetingId;
  public int weekNumber;

  public MeetingWeekEntity(long meetingId, int weekNumber) {
    this.meetingId = meetingId;
    this.weekNumber = weekNumber;
  }
}
