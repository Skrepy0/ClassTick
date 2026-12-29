package com.skrepy.classtick.data.settings;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;

import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.Test;

public class TimetableJsonImportRepositoryTest {
  @Test
  public void usesTheVersionedImportContract() {
    assertEquals(2, TimetableJsonImportRepository.SUPPORTED_SCHEMA_VERSION);
  }

  @Test
  public void preservesSchemaV1ImportPreview() {
    TimetableJsonImportRepository.ImportPreview preview =
        new TimetableJsonImportRepository(null)
            .parse(
                "{\"schemaVersion\":1,\"timetable\":{"
                    + "\"name\":\"旧课表\",\"startDate\":\"2026-09-07\",\"totalWeeks\":2,"
                    + "\"periods\":[{\"number\":1,\"startTime\":\"08:00\",\"endTime\":\"08:50\"}],"
                    + "\"courses\":[{\"name\":\"数学\",\"color\":\"#123456\",\"meetings\":[{"
                    + "\"dayOfWeek\":1,\"mode\":\"PERIODS\",\"startPeriod\":1,\"endPeriod\":1,"
                    + "\"weeks\":[1]}]}]}}");

    assertEquals(1, preview.schemaVersion);
    assertEquals("旧课表", preview.name);
    assertNull(preview.presetName);
    assertEquals(1, preview.periods.size());
  }

  @Test
  public void parsesSchemaV2PresetAndTimetableBundle() {
    TimetableJsonImportRepository.ImportPreview preview =
        new TimetableJsonImportRepository(null)
            .parse(
                "{\"schemaVersion\":2,\"timetable\":{"
                    + "\"name\":\"秋季课表\",\"description\":\"我的课表\","
                    + "\"startDate\":\"2026-09-07\",\"totalWeeks\":20,\"weekStartDay\":1,"
                    + "\"accentColor\":\"#123456\",\"iconKey\":\"leaf\","
                    + "\"preset\":{\"name\":\"标准作息\",\"totalWeeks\":20,\"periods\":[{"
                    + "\"number\":1,\"startTime\":\"08:00\",\"endTime\":\"08:50\"}]},"
                    + "\"courses\":[]}}");

    assertEquals(2, preview.schemaVersion);
    assertEquals("秋季课表", preview.name);
    assertEquals("标准作息", preview.presetName);
    assertEquals(Integer.valueOf(20), preview.presetTotalWeeks);
    assertEquals(1, preview.periods.size());
    assertEquals(1, preview.weekStartDay);
    assertEquals("#123456", preview.accentColor);
    assertEquals("leaf", preview.iconKey);
  }

  @Test
  public void normalizesCombinedVuePressScheduleBundle() {
    TimetableJsonImportRepository.ImportPreview preview =
        new TimetableJsonImportRepository(null)
            .parse(
                "{\"name\":\"Vue课表\",\"config\":{\"firstWeekBeginTime\":\"2026-09-14\","
                    + "\"totalWeek\":2,\"schedules\":[{\"id\":1,\"time\":\"08:00-08:45\"}]},"
                    + "\"data\":[{\"name\":\"数学\",\"displayColor\":\"#123456\","
                    + "\"weekTime\":[1,2],\"dayTime\":[{\"day\":1,\"time\":[1,1]}],"
                    + "\"teachers\":[\"老师\"],\"location\":\"A101\"}]}");

    assertEquals(1, preview.schemaVersion);
    assertEquals("Vue课表", preview.name);
    assertEquals(1, preview.periods.size());
    assertEquals(1, preview.courses.size());
    assertEquals(1, preview.courses.get(0).meetings.size());
    assertEquals("PERIODS", preview.courses.get(0).meetings.get(0).mode);
  }

  @Test
  public void importsSingleAndConsecutiveVuePressPeriods() {
    assertVuePressRange("[2]", 2, 2);
    assertVuePressRange("[1,2,3]", 1, 3);
    assertVuePressRange("[1,3]", 1, 3);
  }

  @Test
  public void separatesGapsInVuePressPeriodListsAndKeepsMeetingDetails() {
    List<TimetableJsonImportRepository.MeetingDraft> meetings = vuePressMeetings("[4,1,2]");
    assertEquals(2, meetings.size());
    assertEquals(Integer.valueOf(1), meetings.get(0).startPeriod);
    assertEquals(Integer.valueOf(2), meetings.get(0).endPeriod);
    assertEquals(Integer.valueOf(4), meetings.get(1).startPeriod);
    assertEquals(Integer.valueOf(4), meetings.get(1).endPeriod);
    for (TimetableJsonImportRepository.MeetingDraft meeting : meetings) {
      assertEquals(3, meeting.dayOfWeek);
      assertEquals(Arrays.asList(1, 2), meeting.weeks);
      assertEquals("A101", meeting.location);
    }
  }

  @Test
  public void rejectsEmptyOrInvalidVuePressPeriodLists() {
    for (String periods : Arrays.asList("[]", "[0]", "[1,5,3]", "[1,1.5,3]", "[3,1]")) {
      assertThrows(
          TimetableJsonImportRepository.ImportException.class, () -> vuePressMeetings(periods));
    }
  }

  private static void assertVuePressRange(String periods, int start, int end) {
    List<TimetableJsonImportRepository.MeetingDraft> meetings = vuePressMeetings(periods);
    assertEquals(1, meetings.size());
    assertEquals(Integer.valueOf(start), meetings.get(0).startPeriod);
    assertEquals(Integer.valueOf(end), meetings.get(0).endPeriod);
  }

  private static List<TimetableJsonImportRepository.MeetingDraft> vuePressMeetings(String periods) {
    String json =
        "{\"config\":{\"firstWeekBeginTime\":\"2026-09-14\",\"totalWeek\":2,\"schedules\":["
            + "{\"time\":\"08:00-08:45\"},{\"time\":\"09:00-09:45\"},"
            + "{\"time\":\"10:00-10:45\"},{\"time\":\"11:00-11:45\"}]},"
            + "\"data\":[{\"name\":\"数学\",\"displayColor\":\"#123456\",\"weekTime\":[1,2],"
            + "\"dayTime\":[{\"day\":3,\"location\":\"A101\",\"time\":"
            + periods
            + "}]}]}";
    return new TimetableJsonImportRepository(null).parse(json).courses.get(0).meetings;
  }

  @Test
  public void allocatesCaseInsensitiveCollisionNamesWithIncrementingSuffixes() {
    Set<String> existing = new HashSet<>(Arrays.asList("秋季课表", "秋季课表 (2)", "Other"));

    assertEquals("秋季课表 (3)", TimetableJsonImportRepository.uniqueName("秋季课表", existing));
    assertEquals("New", TimetableJsonImportRepository.uniqueName("New", existing));
    assertEquals("Other (2)", TimetableJsonImportRepository.uniqueName("other", existing));
  }

  @Test
  public void rejectsSchemaV2WhenPresetWeeksDoNotMatchTimetable() {
    assertThrows(
        TimetableJsonImportRepository.ImportException.class,
        () ->
            new TimetableJsonImportRepository(null)
                .parse(
                    "{\"schemaVersion\":2,\"timetable\":{\"name\":\"课表\",\"startDate\":\"2026-09-07\",\"totalWeeks\":20,\"preset\":{\"name\":\"作息\",\"totalWeeks\":19,\"periods\":[{\"number\":1,\"startTime\":\"08:00\",\"endTime\":\"08:50\"}]},\"courses\":[]}}"));
  }

  @Test
  public void rejectsFractionalWeekNumbers() {
    assertThrows(
        TimetableJsonImportRepository.ImportException.class,
        () ->
            new TimetableJsonImportRepository(null)
                .parse(
                    "{\"schemaVersion\":2,\"timetable\":{\"name\":\"课表\",\"startDate\":\"2026-09-07\",\"totalWeeks\":2,\"preset\":{\"name\":\"作息\",\"totalWeeks\":2,\"periods\":[{\"number\":1,\"startTime\":\"08:00\",\"endTime\":\"08:50\"}]},\"courses\":[{\"name\":\"数学\",\"color\":\"#123456\",\"meetings\":[{\"dayOfWeek\":1,\"mode\":\"PERIODS\",\"startPeriod\":1,\"endPeriod\":1,\"weeks\":[1.5]}]}]}}"));
  }

  @Test
  public void rejectsOverflowWeekNumbers() {
    assertThrows(
        TimetableJsonImportRepository.ImportException.class,
        () ->
            new TimetableJsonImportRepository(null)
                .parse(
                    "{\"schemaVersion\":2,\"timetable\":{\"name\":\"课表\",\"startDate\":\"2026-09-07\",\"totalWeeks\":2,\"preset\":{\"name\":\"作息\",\"totalWeeks\":2,\"periods\":[{\"number\":1,\"startTime\":\"08:00\",\"endTime\":\"08:50\"}]},\"courses\":[{\"name\":\"数学\",\"color\":\"#123456\",\"meetings\":[{\"dayOfWeek\":1,\"mode\":\"PERIODS\",\"startPeriod\":1,\"endPeriod\":1,\"weeks\":[1e20]}]}]}}"));
  }

  @Test
  public void rejectsEmptyInputBeforeJsonParsing() {
    TimetableJsonImportRepository repository = new TimetableJsonImportRepository(null);
    assertThrows(TimetableJsonImportRepository.ImportException.class, () -> repository.parse(null));
    assertThrows(TimetableJsonImportRepository.ImportException.class, () -> repository.parse("  "));
  }
}
