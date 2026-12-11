package com.skrepy.classtick.update;

public final class UpdatePolicy {
  private UpdatePolicy() {}

  public static boolean shouldCheck(boolean enabled, long last, long now) {
    return enabled && (last == 0 || now < last || now - last >= 86400000L);
  }
}
