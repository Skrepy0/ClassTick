package com.skrepy.classtick.data.preferences;

import static org.junit.Assert.assertSame;

import java.util.concurrent.atomic.AtomicReference;
import org.junit.Test;

public class SchedulePreferencesStoreTest {
  @Test
  public void writeFailureIsReportedToListener() {
    SchedulePreferencesStore store = new SchedulePreferencesStore();
    AtomicReference<Throwable> reported = new AtomicReference<>();
    store.setWriteErrorListener(reported::set);
    IllegalStateException failure = new IllegalStateException("write failed");

    store.reportWriteFailure(failure);

    assertSame(failure, reported.get());
  }
}
