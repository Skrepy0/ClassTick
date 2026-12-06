package com.skrepy.classtick.ui.common;

public final class UiCallbackGuard {
  private int generation;
  private boolean destroyed;

  public void destroy() {
    destroyed = true;
  }

  public int nextGeneration() {
    return ++generation;
  }

  public boolean accepts(int callbackGeneration) {
    return !destroyed && callbackGeneration == generation;
  }
}
