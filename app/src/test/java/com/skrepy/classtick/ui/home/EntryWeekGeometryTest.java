package com.skrepy.classtick.ui.home;

import static org.junit.Assert.assertEquals;

import java.util.Arrays;
import org.junit.Test;

public class EntryWeekGeometryTest {
  @Test
  public void currentWeekUsesItsOwnUnionWhenOtherWeekIsTaller() {
    EntryWeekGeometry.Geometry geometry =
        EntryWeekGeometry.forWeek(
            Arrays.asList(
                new EntryWeekGeometry.Span(12, 2, 2), new EntryWeekGeometry.Span(11, 0, 3)),
            12);

    assertEquals(2, geometry.topOffset);
    assertEquals(2, geometry.height);
  }
}
