package com.skrepy.classtick.ui.home;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotSame;
import static org.junit.Assert.assertTrue;

import com.skrepy.classtick.data.home.ScheduleEntry;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.junit.Test;

public class TimetableHomeRendererTest {
  @Test
  public void inputCopiesDaysAndEntriesConfiguration() {
    List<List<ScheduleEntry>> days = mutableDays();
    TimetableHomeRenderer.HomeRenderInput input =
        new TimetableHomeRenderer.HomeRenderInput(
            TimetableHomeRenderer.RenderState.EMPTY,
            "Demo",
            "2026-12-07",
            2,
            4,
            days,
            Collections.emptyList(),
            true,
            true,
            true);

    days.get(0).clear();

    assertEquals(7, input.days.size());
    assertEquals(1, input.days.get(0).size());
    assertTrue(input.showPeriodTimes);
    assertTrue(input.showDayNumbers);
    assertTrue(input.showCourseCategory);
    assertNotSame(days, input.days);
  }

  @Test
  public void renderStateDistinguishesEmptyErrorAndReadySevenDayInputs() {
    assertEquals(7, TimetableHomeRenderer.DAY_COUNT);
    assertFalse(TimetableHomeRenderer.RenderState.EMPTY == TimetableHomeRenderer.RenderState.ERROR);
    assertFalse(
        TimetableHomeRenderer.RenderState.EMPTY == TimetableHomeRenderer.RenderState.EMPTY_WEEK);
    assertFalse(
        TimetableHomeRenderer.RenderState.EMPTY_WEEK == TimetableHomeRenderer.RenderState.ERROR);
    assertFalse(TimetableHomeRenderer.RenderState.READY == TimetableHomeRenderer.RenderState.ERROR);
  }

  private static List<List<ScheduleEntry>> mutableDays() {
    List<List<ScheduleEntry>> days = new ArrayList<>();
    for (int index = 0; index < TimetableHomeRenderer.DAY_COUNT; index++) {
      days.add(new ArrayList<>());
    }
    days.get(0)
        .add(
            new ScheduleEntry(
                1L, "Course", "#123456", null, null, null, 2, 1, "PERIOD", 1, 2, null, null,
                "P1-P2", null));
    return days;
  }
}
