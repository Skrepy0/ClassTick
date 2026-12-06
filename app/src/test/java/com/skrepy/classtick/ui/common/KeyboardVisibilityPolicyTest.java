package com.skrepy.classtick.ui.common;

import static org.junit.Assert.assertArrayEquals;

import org.junit.Test;

public final class KeyboardVisibilityPolicyTest {
  @Test
  public void scrollingUsesExistingRetryDelays() {
    assertArrayEquals(new long[] {0L, 120L, 280L}, KeyboardVisibilityPolicy.retryDelays(true));
  }

  @Test
  public void noScrollingNeedsNoRetries() {
    assertArrayEquals(new long[0], KeyboardVisibilityPolicy.retryDelays(false));
  }

  @Test
  public void visibleImeRetriesEvenWhenScrollBoundsLookClear() {
    assertArrayEquals(
        new long[] {0L, 120L, 280L}, KeyboardVisibilityPolicy.retryDelays(false, true));
  }
}
