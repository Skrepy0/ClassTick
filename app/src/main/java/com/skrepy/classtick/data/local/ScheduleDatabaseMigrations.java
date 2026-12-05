package com.skrepy.classtick.data.local;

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
          database.execSQL(
              "INSERT INTO `timetable_preset` (`id`,`name`,`totalWeeks`,`builtIn`,`createdAt`,`updatedAt`) "
                  + "SELECT `id`, `name` || ' 预设', `totalWeeks`, 0, `createdAt`, `updatedAt` FROM `timetable`");
          database.execSQL("UPDATE `timetable` SET `presetId` = `id`");
          database.execSQL(
              "INSERT INTO `timetable_preset_period` (`presetId`,`number`,`startTime`,`endTime`) "
                  + "SELECT `timetableId`,`number`,`startTime`,`endTime` FROM `period`");
        }
      };

  private ScheduleDatabaseMigrations() {}
}
