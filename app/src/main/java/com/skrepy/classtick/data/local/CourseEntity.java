package com.skrepy.classtick.data.local;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.Index;
import androidx.room.PrimaryKey;

@Entity(
    tableName = "course",
    foreignKeys =
        @ForeignKey(
            entity = TimetableEntity.class,
            parentColumns = "id",
            childColumns = "timetableId",
            onDelete = ForeignKey.CASCADE),
    indices = {@Index(value = {"timetableId"})})
public class CourseEntity {
  @PrimaryKey(autoGenerate = true)
  public long id;

  public long timetableId;
  public String name;

  @NonNull public String color;
  @Nullable public Double credit;
  @Nullable public String category;
  @Nullable public String defaultTeacher;
  @Nullable public String defaultLocation;
  @Nullable public String remarks;

  public long createdAt;
  public long updatedAt;
  public boolean archived;

  public CourseEntity(
      long id,
      long timetableId,
      String name,
      @NonNull String color,
      @Nullable Double credit,
      @Nullable String category,
      @Nullable String defaultTeacher,
      @Nullable String defaultLocation,
      @Nullable String remarks,
      long createdAt,
      long updatedAt,
      boolean archived) {
    this.id = id;
    this.timetableId = timetableId;
    this.name = name;
    this.color = color;
    this.credit = credit;
    this.category = category;
    this.defaultTeacher = defaultTeacher;
    this.defaultLocation = defaultLocation;
    this.remarks = remarks;
    this.createdAt = createdAt;
    this.updatedAt = updatedAt;
    this.archived = archived;
  }

  public boolean hasValidColor() {
    return color != null && color.matches("#[0-9A-Fa-f]{6}");
  }
}
