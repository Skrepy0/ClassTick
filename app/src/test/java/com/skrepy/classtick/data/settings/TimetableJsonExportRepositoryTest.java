package com.skrepy.classtick.data.settings;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import com.skrepy.classtick.data.local.CourseEntity;
import com.skrepy.classtick.data.local.CourseMeetingEntity;
import com.skrepy.classtick.data.local.MeetingWeekEntity;
import com.skrepy.classtick.data.local.PeriodEntity;
import com.skrepy.classtick.data.local.ScheduleDao;
import com.skrepy.classtick.data.local.TimetableEntity;
import com.skrepy.classtick.data.local.TimetablePresetEntity;
import com.skrepy.classtick.data.local.TimetablePresetPeriodEntity;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import org.junit.Test;

public class TimetableJsonExportRepositoryTest {
  @Test
  public void exportsSelectedTimetableWithPresetCoursesMeetingsAndWeeks() throws Exception {
    TimetableEntity timetable =
        new TimetableEntity(
            41L,
            7L,
            "秋季课表",
            "我的课表",
            "2026-09-07",
            20,
            1,
            "#123456",
            "leaf",
            false,
            null,
            null,
            100L,
            200L);
    TimetablePresetEntity preset = new TimetablePresetEntity(7L, "标准作息", 20, false, 1L, 2L);
    List<TimetablePresetPeriodEntity> presetPeriods =
        Arrays.asList(
            new TimetablePresetPeriodEntity(71L, 7L, 1, "08:00", "08:50"),
            new TimetablePresetPeriodEntity(72L, 7L, 2, "09:00", "09:50"));

    ScheduleDao.CourseWithMeetings courseWithMeetings = new ScheduleDao.CourseWithMeetings();
    courseWithMeetings.course =
        new CourseEntity(
            101L, 41L, "数学", "#abcdef", 3.0, "必修", "王老师", "A101", "备注", 10L, 20L, false);
    ScheduleDao.MeetingWithWeeks meetingWithWeeks = new ScheduleDao.MeetingWithWeeks();
    meetingWithWeeks.meeting =
        new CourseMeetingEntity(
            201L, 101L, 1, CourseMeetingEntity.MODE_PERIODS, 1, 2, null, null, "李老师", "A102", "周一");
    meetingWithWeeks.weeks =
        Arrays.asList(new MeetingWeekEntity(201L, 3), new MeetingWeekEntity(201L, 1));
    courseWithMeetings.meetings = Collections.singletonList(meetingWithWeeks);

    TimetableJsonExportRepository repository =
        new TimetableJsonExportRepository(
            new TimetableJsonExportRepository.Reader() {
              @Override
              public TimetableEntity findTimetableById(long timetableId) {
                return timetableId == 41L ? timetable : null;
              }

              @Override
              public TimetablePresetEntity findPresetById(long presetId) {
                return presetId == 7L ? preset : null;
              }

              @Override
              public List<TimetablePresetPeriodEntity> findPresetPeriods(long presetId) {
                return presetPeriods;
              }

              @Override
              public List<ScheduleDao.CourseWithMeetings> findCoursesWithMeetingsForTimetable(
                  long timetableId) {
                return Collections.singletonList(courseWithMeetings);
              }
            });

    String json = repository.exportJson(41L);

    assertTrue(json.startsWith("{\"schemaVersion\":2,\"timetable\":{"));
    assertTrue(json.contains("\"name\":\"秋季课表\""));
    assertTrue(json.contains("\"description\":\"我的课表\""));
    assertTrue(json.contains("\"startDate\":\"2026-09-07\""));
    assertTrue(json.contains("\"totalWeeks\":20"));
    assertTrue(json.contains("\"weekStartDay\":1"));
    assertTrue(json.contains("\"accentColor\":\"#123456\""));
    assertTrue(json.contains("\"iconKey\":\"leaf\""));
    assertTrue(
        json.contains(
            "\"preset\":{\"name\":\"标准作息\",\"totalWeeks\":20,\"periods\":[{\"number\":1,\"startTime\":\"08:00\",\"endTime\":\"08:50\"},{\"number\":2,\"startTime\":\"09:00\",\"endTime\":\"09:50\"}]}"));
    assertTrue(json.contains("\"courses\":[{\"name\":\"数学\",\"color\":\"#abcdef\""));
    assertTrue(json.contains("\"dayOfWeek\":1"));
    assertTrue(json.contains("\"startPeriod\":1,\"endPeriod\":2"));
    assertTrue(json.contains("\"weeks\":[1,3]"));
    assertFalse(json.contains("\"id\""));
  }

  @Test
  public void exportsBoundPresetPeriodsBeforeLegacyTimetableCopy() {
    TimetableJsonExportRepository.Reader reader =
        new TimetableJsonExportRepository.Reader() {
          @Override
          public TimetableEntity findTimetableById(long timetableId) {
            return minimalTimetable();
          }

          @Override
          public TimetablePresetEntity findPresetById(long presetId) {
            return minimalPreset();
          }

          @Override
          public List<TimetablePresetPeriodEntity> findPresetPeriods(long presetId) {
            return Collections.singletonList(
                new TimetablePresetPeriodEntity(1L, 7L, 1, "08:00", "08:50"));
          }

          @Override
          public List<PeriodEntity> findPeriodsForTimetable(long timetableId) {
            return Collections.singletonList(
                new PeriodEntity(2L, 41L, 1, null, "07:30", "08:20", null, true));
          }

          @Override
          public List<ScheduleDao.CourseWithMeetings> findCoursesWithMeetingsForTimetable(
              long timetableId) {
            return Collections.emptyList();
          }
        };

    String json = new TimetableJsonExportRepository(reader).exportJson(41L);

    assertTrue(json.contains("\"startTime\":\"08:00\""));
    assertTrue(json.contains("\"endTime\":\"08:50\""));
    assertFalse(json.contains("\"startTime\":\"07:30\""));
  }

  @Test
  public void exportsDeterministically() {
    TimetableJsonExportRepository.Reader reader = readerWithMinimalTimetable();
    TimetableJsonExportRepository repository = new TimetableJsonExportRepository(reader);

    assertEquals(repository.exportJson(41L), repository.exportJson(41L));
  }

  @Test
  public void rejectsMissingOrDeletedTimetableAndMissingPreset() {
    TimetableJsonExportRepository missingTimetable =
        new TimetableJsonExportRepository(readerWithMinimalTimetable(null, minimalPreset()));
    assertThrows(
        TimetableJsonExportRepository.ExportException.class,
        () -> missingTimetable.exportJson(41L));

    TimetableEntity deleted = minimalTimetable();
    deleted.deletedAt = 99L;
    TimetableJsonExportRepository deletedTimetable =
        new TimetableJsonExportRepository(readerWithMinimalTimetable(deleted, minimalPreset()));
    assertThrows(
        TimetableJsonExportRepository.ExportException.class,
        () -> deletedTimetable.exportJson(41L));

    TimetableJsonExportRepository missingPreset =
        new TimetableJsonExportRepository(readerWithMinimalTimetable(minimalTimetable(), null));
    assertThrows(
        TimetableJsonExportRepository.ExportException.class, () -> missingPreset.exportJson(41L));
  }

  @Test
  public void rejectsUnavailableStore() {
    TimetableJsonExportRepository repository =
        new TimetableJsonExportRepository((ScheduleDao) null);
    TimetableJsonExportRepository.ExportException error =
        assertThrows(
            TimetableJsonExportRepository.ExportException.class, () -> repository.exportJson(41L));
    assertTrue(error.getMessage().contains("unavailable"));
  }

  private static TimetableJsonExportRepository.Reader readerWithMinimalTimetable() {
    return readerWithMinimalTimetable(minimalTimetable(), minimalPreset());
  }

  private static TimetableJsonExportRepository.Reader readerWithMinimalTimetable(
      TimetableEntity timetable, TimetablePresetEntity preset) {
    return new TimetableJsonExportRepository.Reader() {
      @Override
      public TimetableEntity findTimetableById(long timetableId) {
        return timetable;
      }

      @Override
      public TimetablePresetEntity findPresetById(long presetId) {
        return preset;
      }

      @Override
      public List<TimetablePresetPeriodEntity> findPresetPeriods(long presetId) {
        return Collections.emptyList();
      }

      @Override
      public List<ScheduleDao.CourseWithMeetings> findCoursesWithMeetingsForTimetable(
          long timetableId) {
        return Collections.emptyList();
      }
    };
  }

  private static TimetableEntity minimalTimetable() {
    return new TimetableEntity(
        41L, 7L, "课表", null, "2026-09-07", 20, 1, null, null, false, null, null, 1L, 1L);
  }

  private static TimetablePresetEntity minimalPreset() {
    return new TimetablePresetEntity(7L, "预设", 20, false, 1L, 1L);
  }
}
