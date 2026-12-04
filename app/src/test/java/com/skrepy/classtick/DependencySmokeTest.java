package com.skrepy.classtick;

import static org.junit.Assert.assertNotNull;

import androidx.datastore.preferences.core.Preferences;
import androidx.room.RoomDatabase;
import androidx.work.WorkManager;
import org.junit.Test;

public class DependencySmokeTest {
  @Test
  public void persistenceAndBackgroundApisAreAvailable() {
    assertNotNull(RoomDatabase.class);
    assertNotNull(Preferences.class);
    assertNotNull(WorkManager.class);
  }
}
