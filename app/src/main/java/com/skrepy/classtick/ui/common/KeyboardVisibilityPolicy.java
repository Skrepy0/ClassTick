package com.skrepy.classtick.ui.common;

public final class KeyboardVisibilityPolicy {
  private KeyboardVisibilityPolicy() {}

  public static long[] retryDelays(boolean needsScroll) {
    return retryDelays(needsScroll, false);
  }

  public static long[] retryDelays(boolean needsScroll, boolean imeVisible) {
    return needsScroll || imeVisible ? new long[] {0L, 120L, 280L} : new long[0];
  }
}
