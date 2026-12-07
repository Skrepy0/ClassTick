package com.skrepy.classtick.data.settings;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import android.content.Context;
import androidx.room.Room;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.skrepy.classtick.data.local.CourseEntity;
import com.skrepy.classtick.data.local.ScheduleDao;
import com.skrepy.classtick.data.local.ScheduleDatabase;
import com.skrepy.classtick.data.local.TimetableEntity;
import com.skrepy.classtick.data.local.TimetablePresetEntity;
import com.skrepy.classtick.data.local.TimetablePresetPeriodEntity;
import java.util.Collections;
import java.util.List;
import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AndroidJUnit4.class)
public class TimetableJsonImportRepositoryInstrumentedTest {
  @Test
  public void importsSchemaV2WithUniqueNamesAndCompleteBundle() {
    ScheduleDatabase database = newDatabase();
    try {
      ScheduleDao dao = database.scheduleDao();
      dao.insertPreset(new TimetablePresetEntity(5L, "默认", 2, true, 1L, 1L));
      dao.insertPreset(new TimetablePresetEntity(6L, "作息", 2, false, 1L, 1L));
      dao.insertPresetPeriods(
          Collections.singletonList(new TimetablePresetPeriodEntity(61L, 6L, 1, "08:00", "08:50")));
      dao.insertTimetable(
          new TimetableEntity(
              41L,
              5L,
              "Fall 2026",
              null,
              "2026-09-07",
              2,
              1,
              null,
              null,
              true,
              100L,
              200L,
              1L,
              1L));

      long importedTimetableId =
          new TimetableJsonImportRepository(dao).importJson(schemaV2Json("fall 2026", "作息"));

      TimetableEntity importedTimetable = dao.findTimetableById(importedTimetableId);
      assertNotNull(importedTimetable);
      assertNotEquals(41L, importedTimetable.id);
      assertEquals("fall 2026 (2)", importedTimetable.name);
      assertTrue(importedTimetable.presetId > 0L);
      assertNotEquals(6L, importedTimetable.presetId);

      TimetablePresetEntity importedPreset = dao.findPresetById(importedTimetable.presetId);
      assertNotNull(importedPreset);
      assertEquals("作息 (2)", importedPreset.name);
      assertEquals(2, importedPreset.totalWeeks);
      assertTrue(!importedPreset.builtIn);
      assertEquals(importedPreset.id, importedTimetable.presetId);
      assertEquals(1, dao.findPresetPeriods(importedPreset.id).size());

      assertEquals(1, dao.findPeriodsForTimetable(importedTimetable.id).size());
      List<CourseEntity> courses = dao.findCoursesForTimetable(importedTimetable.id);
      assertEquals(1, courses.size());
      ScheduleDao.CourseWithMeetings course = dao.findCourseWithMeetings(courses.get(0).id);
      assertNotNull(course);
      assertEquals("数学", course.course.name);
      assertEquals(1, course.meetings.size());
      assertEquals(2, course.meetings.get(0).weeks.size());
      assertEquals(1, course.meetings.get(0).meeting.dayOfWeek);
      assertEquals("A101", course.meetings.get(0).meeting.location);
    } finally {
      database.close();
    }
  }

  @Test
  public void rollsBackTheWholeBundleWhenChildInsertFails() {
    ScheduleDatabase database = newDatabase();
    try {
      ScheduleDao dao = database.scheduleDao();
      database
          .getOpenHelper()
          .getWritableDatabase()
          .execSQL(
              "CREATE TRIGGER fail_import_meeting BEFORE INSERT ON course_meeting "
                  + "BEGIN SELECT RAISE(ABORT, 'forced import failure'); END");

      try {
        new TimetableJsonImportRepository(dao).importJson(schemaV2Json("Rollback", "Rollback"));
        fail("Expected the injected child constraint failure");
      } catch (RuntimeException expected) {
        assertTrue(
            expected.getMessage() == null
                || expected.getMessage().contains("forced import failure"));
      }

      assertEquals(0, dao.findAllPresets().size());
      assertEquals(0, dao.findAllTimetablesForImport().size());
    } finally {
      database.close();
    }
  }

  private static ScheduleDatabase newDatabase() {
    Context context = ApplicationProvider.getApplicationContext();
    return Room.inMemoryDatabaseBuilder(context, ScheduleDatabase.class)
        .allowMainThreadQueries()
        .build();
  }

  private static String schemaV2Json(String timetableName, String presetName) {
    return "{\"schemaVersion\":2,\"timetable\":{"
        + "\"name\":\""
        + timetableName
        + "\",\"description\":\"Imported\",\"startDate\":\"2026-09-07\","
        + "\"totalWeeks\":2,\"weekStartDay\":1,\"preset\":{"
        + "\"name\":\""
        + presetName
        + "\",\"totalWeeks\":2,\"periods\":[{\"number\":1,\"label\":\"第1节\","
        + "\"startTime\":\"08:00\",\"endTime\":\"08:50\"}]},"
        + "\"courses\":[{\"name\":\"数学\",\"color\":\"#123456\",\"credit\":3.0,"
        + "\"category\":\"必修\",\"meetings\":[{\"dayOfWeek\":1,"
        + "\"mode\":\"PERIODS\",\"startPeriod\":1,\"endPeriod\":1,"
        + "\"weeks\":[1,2],\"teacher\":\"王老师\",\"location\":\"A101\"}]}]}}";
  }
}
