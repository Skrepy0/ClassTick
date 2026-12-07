package com.skrepy.classtick;

import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

public final class AppExecutors {
  private AppExecutors() {}

  /** Keeps writes ordered, but releases the worker and its stack after ten idle seconds. */
  public static ThreadPoolExecutor newSerialExecutor() {
    return new ThreadPoolExecutor(0, 1, 10, TimeUnit.SECONDS, new LinkedBlockingQueue<>());
  }
}
