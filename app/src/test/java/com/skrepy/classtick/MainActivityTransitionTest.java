package com.skrepy.classtick;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.skrepy.classtick.ui.home.TimetableHomeUiState;
import java.util.Collections;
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

  @Test
  public void emptyWeekDoesNotPreservePreviousGridDuringTransition() {
    TimetableHomeUiState.EmptyWeek emptyWeek =
        new TimetableHomeUiState.EmptyWeek(
            "Demo", "2026-02-23", 17, 18, Collections.emptyList());

    assertFalse(MainActivity.shouldPreserveTransitionGrid(true, 1, emptyWeek));
  }

  @Test
  public void readyWeekPreservesPreviousGridDuringTransition() {
    TimetableHomeUiState.Ready readyWeek =
        new TimetableHomeUiState.Ready(
            "Demo", "2026-02-23", 17, 18, Collections.emptyList(), Collections.emptyList());

    assertTrue(MainActivity.shouldPreserveTransitionGrid(true, 1, readyWeek));
  }
}
