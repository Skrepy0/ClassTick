package com.skrepy.classtick;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class MainActivityTransitionTest {
  @Test
  public void ordinaryRefreshDoesNotAnimate() {
    assertFalse(MainActivity.shouldAnimateWeekGrid(0));
  }

  @Test
  public void weekChangeKeepsDirectionalAnimation() {
    assertTrue(MainActivity.shouldAnimateWeekGrid(-1));
    assertTrue(MainActivity.shouldAnimateWeekGrid(1));
  }
}
