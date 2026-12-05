package com.skrepy.classtick.data.preferences;

import android.content.Context;
import androidx.annotation.Nullable;
import androidx.datastore.core.DataStore;
import androidx.datastore.preferences.core.MutablePreferences;
import androidx.datastore.preferences.core.PreferenceDataStoreFactory;
import androidx.datastore.preferences.core.Preferences;
import java.io.File;
import java.util.Collections;
import java.util.concurrent.Executor;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import kotlin.coroutines.Continuation;
import kotlin.coroutines.EmptyCoroutineContext;
import kotlin.jvm.functions.Function0;
import kotlin.jvm.functions.Function2;
import kotlinx.coroutines.BuildersKt;
import kotlinx.coroutines.CoroutineScope;
import kotlinx.coroutines.CoroutineScopeKt;
import kotlinx.coroutines.Dispatchers;
import kotlinx.coroutines.flow.FlowKt;

public class SchedulePreferencesStore {
  public interface ActiveTimetableCallback {
    void onLoaded(@Nullable Long timetableId);

    void onError(Throwable error);
  }

  public interface LastViewedWeekCallback {
    void onLoaded(@Nullable Integer weekNumber);

    void onError(Throwable error);
  }

  public interface LocaleModeCallback {
    void onLoaded(@Nullable String mode);

    void onError(Throwable error);
  }

  private static volatile DataStore<Preferences> dataStore;
  private final Executor executor;
  @Nullable private final ExecutorService executorService;
  @Nullable private final Context context;

  public SchedulePreferencesStore(Context context) {
    this.context = context.getApplicationContext();
    this.executorService = Executors.newSingleThreadExecutor();
    this.executor = executorService;
  }

  protected SchedulePreferencesStore() {
    this.context = null;
    this.executorService = null;
    this.executor = Runnable::run;
  }

  public void readActiveTimetableId(ActiveTimetableCallback callback) {
    read(
        preferences -> callback.onLoaded(preferences.get(SchedulePreferences.ACTIVE_TIMETABLE_ID)),
        callback::onError);
  }

  public void readLastViewedWeek(LastViewedWeekCallback callback) {
    read(
        preferences -> callback.onLoaded(preferences.get(SchedulePreferences.LAST_VIEWED_WEEK)),
        callback::onError);
  }

  public void readLocaleMode(LocaleModeCallback callback) {
    read(
        preferences -> callback.onLoaded(preferences.get(SchedulePreferences.LOCALE_MODE)),
        callback::onError);
  }

  public void writeLocaleMode(String mode) {
    if (!SchedulePreferences.isSupportedLocaleMode(mode)) {
      return;
    }
    try {
      executor.execute(
          () -> {
            try {
              update(
                  new Function2<Preferences, Continuation<? super Preferences>, Object>() {
                    @Override
                    public Object invoke(
                        Preferences preferences, Continuation<? super Preferences> continuation) {
                      MutablePreferences mutablePreferences = preferences.toMutablePreferences();
                      mutablePreferences.set(SchedulePreferences.LOCALE_MODE, mode);
                      return mutablePreferences.toPreferences();
                    }
                  });
            } catch (Throwable ignored) {
              // Preference persistence must not crash the settings screen.
            }
          });
    } catch (RejectedExecutionException ignored) {
      // The owning Activity may have already been destroyed.
    }
  }

  public void writeLocaleModeAndWait(String mode) {
    if (!SchedulePreferences.isSupportedLocaleMode(mode)) {
      return;
    }
    try {
      update(
          new Function2<Preferences, Continuation<? super Preferences>, Object>() {
            @Override
            public Object invoke(
                Preferences preferences, Continuation<? super Preferences> continuation) {
              MutablePreferences mutablePreferences = preferences.toMutablePreferences();
              mutablePreferences.set(SchedulePreferences.LOCALE_MODE, mode);
              return mutablePreferences.toPreferences();
            }
          });
    } catch (Throwable ignored) {
      // Preference persistence must not crash the settings screen.
    }
  }

  public void writeActiveTimetableId(long timetableId) {
    try {
      executor.execute(
          () -> {
            try {
              update(
                  new Function2<Preferences, Continuation<? super Preferences>, Object>() {
                    @Override
                    public Object invoke(
                        Preferences preferences, Continuation<? super Preferences> continuation) {
                      MutablePreferences mutablePreferences = preferences.toMutablePreferences();
                      mutablePreferences.set(SchedulePreferences.ACTIVE_TIMETABLE_ID, timetableId);
                      return mutablePreferences.toPreferences();
                    }
                  });
            } catch (Throwable ignored) {
              // Preference persistence must not crash the timetable screen.
            }
          });
    } catch (RejectedExecutionException ignored) {
      // The owning ViewModel may have already been cleared.
    }
  }

  public void close() {
    if (executorService != null) {
      executorService.shutdownNow();
    }
  }

  private void read(
      java.util.function.Consumer<Preferences> onLoaded,
      java.util.function.Consumer<Throwable> onError) {
    try {
      executor.execute(
          () -> {
            try {
              onLoaded.accept(readSnapshot());
            } catch (Throwable error) {
              onError.accept(error);
            }
          });
    } catch (RejectedExecutionException error) {
      onError.accept(error);
    }
  }

  private Preferences readSnapshot() throws InterruptedException {
    return BuildersKt.runBlocking(
        EmptyCoroutineContext.INSTANCE,
        new Function2<CoroutineScope, Continuation<? super Preferences>, Object>() {
          @Override
          public Object invoke(
              CoroutineScope scope, Continuation<? super Preferences> continuation) {
            return FlowKt.first(getDataStore().getData(), continuation);
          }
        });
  }

  private Preferences update(
      Function2<Preferences, Continuation<? super Preferences>, Object> transform)
      throws InterruptedException {
    return BuildersKt.runBlocking(
        EmptyCoroutineContext.INSTANCE,
        new Function2<CoroutineScope, Continuation<? super Preferences>, Object>() {
          @Override
          public Object invoke(
              CoroutineScope scope, Continuation<? super Preferences> continuation) {
            return getDataStore().updateData(transform, continuation);
          }
        });
  }

  private DataStore<Preferences> getDataStore() {
    DataStore<Preferences> localStore = dataStore;
    if (localStore == null) {
      synchronized (SchedulePreferencesStore.class) {
        localStore = dataStore;
        if (localStore == null) {
          if (context == null) {
            throw new IllegalStateException("Context is required for DataStore access");
          }
          Context applicationContext = context;
          localStore =
              PreferenceDataStoreFactory.INSTANCE.create(
                  null,
                  Collections.emptyList(),
                  CoroutineScopeKt.CoroutineScope(Dispatchers.getIO()),
                  new Function0<File>() {
                    @Override
                    public File invoke() {
                      File directory = new File(applicationContext.getFilesDir(), "datastore");
                      if (!directory.exists() && !directory.mkdirs()) {
                        throw new IllegalStateException("Unable to create DataStore directory");
                      }
                      return new File(directory, "schedule.preferences_pb");
                    }
                  });
          dataStore = localStore;
        }
      }
    }
    return localStore;
  }
}
