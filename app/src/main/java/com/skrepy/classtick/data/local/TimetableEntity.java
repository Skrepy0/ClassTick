package com.skrepy.classtick.data.local;

import androidx.annotation.Nullable;
import androidx.room.Entity;
import androidx.room.Ignore;
import androidx.room.Index;
import androidx.room.PrimaryKey;

@Entity(
    tableName = "timetable",
    indices = {@Index(value = {"presetId"})})
public class TimetableEntity {
  @PrimaryKey(autoGenerate = true)
  public long id;

  public long presetId;
  public String name;

  @Nullable public String description;

  public String startDate;
  public int totalWeeks;
  public int weekStartDay;

  @Nullable public String accentColor;

  @Nullable public String iconKey;

  public boolean archived;
  @Nullable public Long deletedAt;
  @Nullable public Long purgeAt;
  public long createdAt;
  public long updatedAt;

  @Ignore
  public TimetableEntity(
      long id,
      String name,
      @Nullable String description,
      String startDate,
      int totalWeeks,
      int weekStartDay,
      @Nullable String accentColor,
      @Nullable String iconKey,
      boolean archived,
      @Nullable Long deletedAt,
      @Nullable Long purgeAt,
      long createdAt,
      long updatedAt) {
    this(
        id,
        0L,
        name,
        description,
        startDate,
        totalWeeks,
        weekStartDay,
        accentColor,
        iconKey,
        archived,
        deletedAt,
        purgeAt,
        createdAt,
        updatedAt);
  }

  public TimetableEntity(
      long id,
      long presetId,
      String name,
      @Nullable String description,
      String startDate,
      int totalWeeks,
      int weekStartDay,
      @Nullable String accentColor,
      @Nullable String iconKey,
      boolean archived,
      @Nullable Long deletedAt,
      @Nullable Long purgeAt,
      long createdAt,
      long updatedAt) {
    this.id = id;
    this.presetId = presetId;
    this.name = name;
    this.description = description;
    this.startDate = startDate;
    this.totalWeeks = totalWeeks;
    this.weekStartDay = weekStartDay;
    this.accentColor = accentColor;
    this.iconKey = iconKey;
    this.archived = archived;
    this.deletedAt = deletedAt;
    this.purgeAt = purgeAt;
    this.createdAt = createdAt;
    this.updatedAt = updatedAt;
  }
}
