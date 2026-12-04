package com.skrepy.classtick.data.cleanup;

import androidx.annotation.Nullable;

public final class RecycleBinCleanupPolicy {
  private RecycleBinCleanupPolicy() {}

  public static boolean isDue(@Nullable Long purgeAt, long now) {
    return purgeAt != null && purgeAt <= now;
  }
}
