package com.skrepy.classtick.update;

import static org.junit.Assert.assertEquals;

import java.util.concurrent.atomic.AtomicInteger;
import org.junit.Test;

public class UpdateCallbacksTest {
  @Test
  public void completionWaitsUntilOwnerReturns() {
    UpdateCallbacks callbacks = new UpdateCallbacks();
    AtomicInteger installs = new AtomicInteger();
    callbacks.enqueue(installs::incrementAndGet, () -> {});
    assertEquals(0, installs.get());
    callbacks.resume();
    assertEquals(1, installs.get());
    callbacks.resume();
    assertEquals(1, installs.get());
  }

  @Test
  public void destroyingOwnerDiscardsDownloadedFileWithoutInstalling() {
    UpdateCallbacks callbacks = new UpdateCallbacks();
    AtomicInteger installs = new AtomicInteger();
    AtomicInteger deletions = new AtomicInteger();
    callbacks.enqueue(installs::incrementAndGet, deletions::incrementAndGet);
    callbacks.close();
    callbacks.resume();
    callbacks.enqueue(installs::incrementAndGet, deletions::incrementAndGet);
    assertEquals(0, installs.get());
    assertEquals(2, deletions.get());
  }

  @Test
  public void stoppedOwnerDoesNotReceiveCallbacks() {
    UpdateCallbacks callbacks = new UpdateCallbacks();
    AtomicInteger deliveries = new AtomicInteger();
    callbacks.resume();
    callbacks.pause();
    callbacks.enqueue(deliveries::incrementAndGet, () -> {});
    assertEquals(0, deliveries.get());
    callbacks.resume();
    assertEquals(1, deliveries.get());
  }
}
