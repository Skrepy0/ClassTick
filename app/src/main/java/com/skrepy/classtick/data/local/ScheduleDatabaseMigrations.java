package com.skrepy.classtick.data.local;

import android.content.ContentValues;
import android.database.Cursor;
import androidx.room.migration.Migration;
import androidx.sqlite.db.SupportSQLiteDatabase;

public final class ScheduleDatabaseMigrations {
  public static final Migration MIGRATION_1_2 =
      new Migration(1, 2) {
        @Override
        public void migrate(SupportSQLiteDatabase database) {
          database.execSQL(
              "CREATE TABLE IF NOT EXISTS `timetable_preset` ("
                  + "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,"
                  + "`name` TEXT NOT NULL,"
                  + "`totalWeeks` INTEGER NOT NULL,"
                  + "`builtIn` INTEGER NOT NULL,"
                  + "`createdAt` INTEGER NOT NULL,"
                  + "`updatedAt` INTEGER NOT NULL)");
          database.execSQL(
              "CREATE UNIQUE INDEX IF NOT EXISTS `index_timetable_preset_name` "
                  + "ON `timetable_preset` (`name`)");
          database.execSQL("ALTER TABLE `timetable` ADD COLUMN `presetId` INTEGER NOT NULL DEFAULT 0");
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
          try (Cursor cursor = database.query(
              "SELECT `id`,`name`,`totalWeeks`,`createdAt`,`updatedAt` FROM `timetable`")) {
            while (cursor.moveToNext()) {
              long id = cursor.getLong(0);
              String baseName = cursor.getString(1) + " 预设";
              String name = baseName;
              int suffix = 2;
              while (true) {
                try (Cursor existing = database.query(
                    "SELECT `id` FROM `timetable_preset` WHERE `name` = ? LIMIT 1",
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

  private ScheduleDatabaseMigrations() {}
}
