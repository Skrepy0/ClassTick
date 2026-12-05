package com.skrepy.classtick.data.local;

import android.content.ContentValues;
import android.database.Cursor;
import androidx.room.migration.Migration;
import androidx.sqlite.db.SupportSQLiteDatabase;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public final class ScheduleDatabaseMigrations {
  public static final Migration MIGRATION_1_2 =
      new Migration(1, 2) {
        @Override
        public void migrate(SupportSQLiteDatabase database) {
          database.execSQL(
              "CREATE TABLE IF NOT EXISTS `timetable_preset` ("
                  + "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,"
                  + "`name` TEXT NOT NULL COLLATE NOCASE,"
                  + "`totalWeeks` INTEGER NOT NULL,"
                  + "`builtIn` INTEGER NOT NULL,"
                  + "`createdAt` INTEGER NOT NULL,"
                  + "`updatedAt` INTEGER NOT NULL)");
          database.execSQL(
              "CREATE UNIQUE INDEX IF NOT EXISTS `index_timetable_preset_name` "
                  + "ON `timetable_preset` (`name` COLLATE NOCASE)");
          database.execSQL(
              "ALTER TABLE `timetable` ADD COLUMN `presetId` INTEGER NOT NULL DEFAULT 0");
          database.execSQL(
              "CREATE INDEX IF NOT EXISTS `index_timetable_presetId` ON `timetable` (`presetId`)");
          database.execSQL(
              "CREATE TABLE IF NOT EXISTS `timetable_preset_period` ("
                  + "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,"
                  + "`presetId` INTEGER NOT NULL,"
                  + "`number` INTEGER NOT NULL,"
                  + "`startTime` TEXT NOT NULL,"
                  + "`endTime` TEXT NOT NULL,"
                  + "FOREIGN KEY(`presetId`) REFERENCES `timetable_preset`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE)");
          database.execSQL(
              "CREATE INDEX IF NOT EXISTS `index_timetable_preset_period_presetId` "
                  + "ON `timetable_preset_period` (`presetId`)");
          database.execSQL(
              "CREATE UNIQUE INDEX IF NOT EXISTS `index_timetable_preset_period_presetId_number` "
                  + "ON `timetable_preset_period` (`presetId`, `number`)");
          try (Cursor cursor =
              database.query(
                  "SELECT `id`,`name`,`totalWeeks`,`createdAt`,`updatedAt` FROM `timetable`")) {
            while (cursor.moveToNext()) {
              long id = cursor.getLong(0);
              String baseName = cursor.getString(1) + " 预设";
              String name = baseName;
              int suffix = 2;
              while (true) {
                try (Cursor existing =
                    database.query(
                        "SELECT `id` FROM `timetable_preset` WHERE `name` = ? COLLATE NOCASE LIMIT 1",
                        new String[] {name})) {
                  if (!existing.moveToFirst()) break;
                }
                name = baseName + " (" + suffix++ + ")";
              }
              ContentValues values = new ContentValues();
              values.put("id", id);
              values.put("name", name);
              values.put("totalWeeks", cursor.getInt(2));
              values.put("builtIn", 0);
              values.put("createdAt", cursor.getLong(3));
              values.put("updatedAt", cursor.getLong(4));
              database.insert("timetable_preset", 0, values);
            }
          }
          database.execSQL("UPDATE `timetable` SET `presetId` = `id`");
          database.execSQL(
              "INSERT INTO `timetable_preset_period` (`presetId`,`number`,`startTime`,`endTime`) "
                  + "SELECT `timetableId`,`number`,`startTime`,`endTime` FROM `period`");
        }
      };

  public static final Migration MIGRATION_2_3 =
      new Migration(2, 3) {
        @Override
        public void migrate(SupportSQLiteDatabase database) {
          normalizePresetNames(database);
          database.execSQL("DROP INDEX IF EXISTS `index_timetable_preset_name`");
          database.execSQL(
              "CREATE UNIQUE INDEX `index_timetable_preset_name` "
                  + "ON `timetable_preset` (`name` COLLATE NOCASE)");
          long builtInId = -1L;
          try (Cursor cursor =
              database.query("SELECT `id` FROM `timetable_preset` WHERE `builtIn` = 1 LIMIT 1")) {
            if (cursor.moveToFirst()) {
              builtInId = cursor.getLong(0);
            }
          }
          if (builtInId < 0L) {
            renameDefaultConflicts(database, -1L);
            ContentValues values = new ContentValues();
            values.put("name", "默认");
            values.put("totalWeeks", 16);
            values.put("builtIn", 1);
            long now = System.currentTimeMillis();
            values.put("createdAt", now);
            values.put("updatedAt", now);
            builtInId = database.insert("timetable_preset", 0, values);
            for (int number = 1; number <= 12; number++) {
              int startMinutes = 8 * 60 + (number - 1) * 50;
              int endMinutes = startMinutes + 45;
              ContentValues period = new ContentValues();
              period.put("presetId", builtInId);
              period.put("number", number);
              period.put(
                  "startTime",
                  String.format(
                      java.util.Locale.ROOT, "%02d:%02d", startMinutes / 60, startMinutes % 60));
              period.put(
                  "endTime",
                  String.format(
                      java.util.Locale.ROOT, "%02d:%02d", endMinutes / 60, endMinutes % 60));
              database.insert("timetable_preset_period", 0, period);
            }
          } else {
            renameDefaultConflicts(database, builtInId);
            ContentValues values = new ContentValues();
            values.put("name", "默认");
            database.update(
                "timetable_preset", 0, values, "id = ?", new String[] {String.valueOf(builtInId)});
          }
        }
      };

  private static void normalizePresetNames(SupportSQLiteDatabase database) {
    Set<String> usedNames = new HashSet<>();
    try (Cursor cursor =
        database.query("SELECT `id`,`name` FROM `timetable_preset` ORDER BY `id`")) {
      while (cursor.moveToNext()) {
        long id = cursor.getLong(0);
        String originalName = cursor.getString(1);
        String normalizedName = originalName;
        int suffix = 2;
        String normalizedKey = normalizedName.toLowerCase(Locale.ROOT);
        while (usedNames.contains(normalizedKey) || nameExists(database, normalizedName, id)) {
          normalizedName = originalName + " (" + suffix++ + ")";
          normalizedKey = normalizedName.toLowerCase(Locale.ROOT);
        }
        usedNames.add(normalizedKey);
        if (!originalName.equals(normalizedName)) {
          ContentValues values = new ContentValues();
          values.put("name", normalizedName);
          database.update(
              "timetable_preset", 0, values, "id = ?", new String[] {String.valueOf(id)});
        }
      }
    }
  }

  private static boolean nameExists(SupportSQLiteDatabase database, String name, long excludedId) {
    try (Cursor cursor =
        database.query(
            "SELECT `id` FROM `timetable_preset` "
                + "WHERE `name` = ? COLLATE NOCASE AND `id` <> ? LIMIT 1",
            new String[] {name, String.valueOf(excludedId)})) {
      return cursor.moveToFirst();
    }
  }

  private static void renameDefaultConflicts(SupportSQLiteDatabase database, long excludedId) {
    List<Long> conflicts = new ArrayList<>();
    String selection =
        excludedId < 0L ? "name = ? COLLATE NOCASE" : "name = ? COLLATE NOCASE AND id <> ?";
    String[] args =
        excludedId < 0L ? new String[] {"默认"} : new String[] {"默认", String.valueOf(excludedId)};
    try (Cursor cursor =
        database.query("SELECT `id` FROM `timetable_preset` WHERE " + selection, args)) {
      while (cursor.moveToNext()) {
        conflicts.add(cursor.getLong(0));
      }
    }
    int suffix = 2;
    for (Long conflictId : conflicts) {
      String candidate;
      do {
        candidate = "默认 (" + suffix++ + ")";
        try (Cursor cursor =
            database.query(
                "SELECT `id` FROM `timetable_preset` WHERE `name` = ? COLLATE NOCASE LIMIT 1",
                new String[] {candidate})) {
          if (!cursor.moveToFirst()) {
            break;
          }
        }
      } while (true);
      ContentValues values = new ContentValues();
      values.put("name", candidate);
      database.update(
          "timetable_preset", 0, values, "id = ?", new String[] {String.valueOf(conflictId)});
    }
  }

  private ScheduleDatabaseMigrations() {}
}
