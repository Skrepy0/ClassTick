package com.skrepy.classtick.data.local;

import androidx.annotation.NonNull;
import androidx.room.ColumnInfo;
import androidx.room.Entity;
import androidx.room.Index;
import androidx.room.PrimaryKey;

@Entity(
    tableName = "timetable_preset",
    indices = {
      @Index(
          value = {"name"},
          unique = true)
    })
public class TimetablePresetEntity {
  @PrimaryKey(autoGenerate = true)
  public long id;

  @ColumnInfo(collate = ColumnInfo.NOCASE)
  @NonNull
  public String name;

  public int totalWeeks;
  public boolean builtIn;
  public long createdAt;
  public long updatedAt;

  public TimetablePresetEntity(
      long id, String name, int totalWeeks, boolean builtIn, long createdAt, long updatedAt) {
    this.id = id;
    this.name = name;
    this.totalWeeks = totalWeeks;
    this.builtIn = builtIn;
    this.createdAt = createdAt;
    this.updatedAt = updatedAt;
  }
}
