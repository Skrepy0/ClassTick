package com.skrepy.classtick.update;

import java.util.ArrayDeque;

/** Main-thread queue: preserve completions while stopped, dispose them when destroyed. */
final class UpdateCallbacks {
  private final ArrayDeque<Runnable[]> queue = new ArrayDeque<>();
  private boolean resumed;
  private boolean closed;

  void enqueue(Runnable deliver, Runnable discard) {
    if (closed) {
      discard.run();
      return;
    }
    queue.addLast(new Runnable[] {deliver, discard});
    drain();
  }

  void resume() {
    resumed = true;
    drain();
  }

  void pause() {
    resumed = false;
  }

  void close() {
    closed = true;
    while (!queue.isEmpty()) queue.removeFirst()[1].run();
  }

  private void drain() {
    while (resumed && !closed && !queue.isEmpty()) queue.removeFirst()[0].run();
  }
}
