package com.skrepy.classtick.ui.home;

public final class WeekSwipeGesture {
  private WeekSwipeGesture() {}

  public enum Direction {
    NONE,
    PREVIOUS,
    NEXT
  }

  public static Direction resolve(boolean eligible, float deltaX, float deltaY, float threshold) {
    if (!eligible || Math.abs(deltaX) < threshold || Math.abs(deltaX) <= Math.abs(deltaY)) {
      return Direction.NONE;
    }
    return deltaX < 0 ? Direction.NEXT : Direction.PREVIOUS;
  }
}
