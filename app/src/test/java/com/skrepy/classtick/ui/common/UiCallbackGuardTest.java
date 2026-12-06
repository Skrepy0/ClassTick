package com.skrepy.classtick.ui.common;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public final class UiCallbackGuardTest {
  @Test
  public void callbacksAreRejectedAfterDestroy() {
    UiCallbackGuard guard = new UiCallbackGuard();
    int generation = guard.nextGeneration();

    guard.destroy();

    assertFalse(guard.accepts(generation));
  }

  @Test
  public void callbacksFromOlderGenerationsAreRejected() {
    UiCallbackGuard guard = new UiCallbackGuard();
    int firstGeneration = guard.nextGeneration();
    int currentGeneration = guard.nextGeneration();

    assertFalse(guard.accepts(firstGeneration));
    assertTrue(guard.accepts(currentGeneration));
  }

  @Test
  public void currentGenerationIsAccepted() {
    UiCallbackGuard guard = new UiCallbackGuard();
    int generation = guard.nextGeneration();

    assertTrue(guard.accepts(generation));
  }
}
