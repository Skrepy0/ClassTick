package com.skrepy.classtick;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Future;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.Test;

public class AppExecutorsTest {
  @Test
  public void idleWorkerExitsAndLaterWorkStillRuns() throws Exception {
    ThreadPoolExecutor executor = AppExecutors.newSerialExecutor();
    CountDownLatch workerExited = new CountDownLatch(1);
    AtomicInteger created = new AtomicInteger();
    // Exercise the same timeout path without adding ten seconds to the unit test suite.
    executor.setKeepAliveTime(20, TimeUnit.MILLISECONDS);
    executor.setThreadFactory(
        work -> {
          created.incrementAndGet();
          return new Thread(
              () -> {
                try {
                  work.run();
                } finally {
                  workerExited.countDown();
                }
              });
        });
    try {
      assertEquals(1, (int) executor.submit(() -> 1).get(5, TimeUnit.SECONDS));
      assertTrue(workerExited.await(5, TimeUnit.SECONDS));
      assertEquals(0, executor.getPoolSize());
      assertEquals(2, (int) executor.submit(() -> 2).get(5, TimeUnit.SECONDS));
      assertEquals(2, created.get());
    } finally {
      executor.shutdownNow();
    }
  }

  @Test
  public void queuedWritesRemainSerialAndInSubmissionOrder() throws Exception {
    ThreadPoolExecutor executor = AppExecutors.newSerialExecutor();
    CountDownLatch release = new CountDownLatch(1);
    List<Integer> writes = new ArrayList<>();
    try {
      executor.submit(
          () -> {
            release.await();
            return null;
          });
      Future<?> last = null;
      for (int value = 0; value < 100; value++) {
        int captured = value;
        last = executor.submit(() -> writes.add(captured));
      }
      release.countDown();
      last.get(5, TimeUnit.SECONDS);
      assertEquals(100, writes.size());
      for (int value = 0; value < 100; value++) {
        assertEquals(value, (int) writes.get(value));
      }
    } finally {
      release.countDown();
      executor.shutdownNow();
    }
  }
}
