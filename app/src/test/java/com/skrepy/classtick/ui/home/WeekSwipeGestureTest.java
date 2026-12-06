package com.skrepy.classtick.ui.home;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class WeekSwipeGestureTest {
  @Test
  public void requiresEligibleHorizontalGesturePastThreshold() {
    assertEquals(WeekSwipeGesture.Direction.NONE, WeekSwipeGesture.resolve(false, -90f, 4f, 56f));
    assertEquals(WeekSwipeGesture.Direction.NONE, WeekSwipeGesture.resolve(true, -40f, 2f, 56f));
    assertEquals(WeekSwipeGesture.Direction.NONE, WeekSwipeGesture.resolve(true, -90f, 120f, 56f));
    assertEquals(WeekSwipeGesture.Direction.NEXT, WeekSwipeGesture.resolve(true, -90f, 12f, 56f));
    assertEquals(
        WeekSwipeGesture.Direction.PREVIOUS, WeekSwipeGesture.resolve(true, 90f, 12f, 56f));
  }
}
