package com.skrepy.classtick.data.preferences;

import android.content.Context;
import android.util.Log;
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
import java.util.function.Consumer;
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
  private static final String TAG = "SchedulePreferencesStore";

  public static final class InterfaceSettings {
    @Nullable public final String themeColor;
    @Nullable public final String backgroundUri;
    public final int backgroundBlur;
    public final int backgroundOpacity;
    public final boolean showPeriodTimes;
    public final boolean showDayNumbers;
    public final boolean showCourseCategory;

    InterfaceSettings(
        @Nullable String themeColor,
        @Nullable String backgroundUri,
        int backgroundBlur,
        int backgroundOpacity,
        boolean showPeriodTimes,
        boolean showDayNumbers,
        boolean showCourseCategory) {
      this.themeColor = themeColor;
      this.backgroundUri = backgroundUri;
      this.backgroundBlur = backgroundBlur;
      this.backgroundOpacity = backgroundOpacity;
      this.showPeriodTimes = showPeriodTimes;
      this.showDayNumbers = showDayNumbers;
      this.showCourseCategory = showCourseCategory;
    }
  }

  public interface InterfaceSettingsCallback {
    void onLoaded(InterfaceSettings settings);

    void onError(Throwable error);
  }

  public interface ActiveTimetableCallback {
    void onLoaded(@Nullable Long timetableId);

    void onError(Throwable error);
  }

  public interface LastViewedWeekCallback {
    void onLoaded(@Nullable Integer weekNumber);

    void onError(Throwable error);
  }

  public interface ShowAllCoursesCallback {
    void onLoaded(boolean showAllCourses);

    void onError(Throwable error);
  }

  public interface LocaleModeCallback {
    void onLoaded(@Nullable String mode);

    void onError(Throwable error);
  }

  public interface ClassReminderMinutesCallback {
    void onLoaded(int minutes);

    void onError(Throwable error);
  }

  private static volatile DataStore<Preferences> dataStore;
  private final Executor executor;
  @Nullable private final ExecutorService executorService;
  @Nullable private final Context context;
  @Nullable private volatile Consumer<Throwable> writeErrorListener;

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

  public void setWriteErrorListener(@Nullable Consumer<Throwable> listener) {
    writeErrorListener = listener;
  }

  void reportWriteFailure(Throwable error) {
    Consumer<Throwable> listener = writeErrorListener;
    if (listener != null) {
      listener.accept(error);
    } else {
      Log.e(TAG, "Failed to persist preferences", error);
    }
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

  public void readShowAllCourses(ShowAllCoursesCallback callback) {
    if (context == null) {
      callback.onLoaded(false);
      return;
    }
    read(
        preferences -> {
          Boolean value = preferences.get(SchedulePreferences.SHOW_ALL_COURSES);
          callback.onLoaded(Boolean.TRUE.equals(value));
        },
        callback::onError);
  }

  public void readLocaleMode(LocaleModeCallback callback) {
    read(
        preferences -> callback.onLoaded(preferences.get(SchedulePreferences.LOCALE_MODE)),
        callback::onError);
  }

  public void readClassReminderMinutes(ClassReminderMinutesCallback callback) {
    if (context == null) {
      callback.onLoaded(SchedulePreferences.DEFAULT_CLASS_REMINDER_MINUTES);
      return;
    }
    read(
        preferences -> {
          Integer value = preferences.get(SchedulePreferences.CLASS_REMINDER_MINUTES);
          callback.onLoaded(
              SchedulePreferences.normalizeClassReminderMinutes(
                  value == null ? SchedulePreferences.DEFAULT_CLASS_REMINDER_MINUTES : value));
        },
        callback::onError);
  }

  public void readInterfaceSettings(InterfaceSettingsCallback callback) {
    if (context == null) {
      callback.onLoaded(new InterfaceSettings(null, null, 0, 100, true, false, true));
      return;
    }
    read(
        preferences -> {
          Integer blur = preferences.get(SchedulePreferences.TIMETABLE_BACKGROUND_BLUR);
          Integer opacity = preferences.get(SchedulePreferences.TIMETABLE_BACKGROUND_OPACITY);
          Boolean showTimes = preferences.get(SchedulePreferences.SHOW_PERIOD_TIMES);
          Boolean showDays = preferences.get(SchedulePreferences.SHOW_DAY_NUMBERS);
          Boolean showCategory = preferences.get(SchedulePreferences.SHOW_COURSE_CATEGORY);
          callback.onLoaded(
              new InterfaceSettings(
                  preferences.get(SchedulePreferences.THEME_COLOR),
                  preferences.get(SchedulePreferences.TIMETABLE_BACKGROUND_URI),
                  blur == null ? 0 : Math.max(0, Math.min(24, blur)),
                  opacity == null ? 100 : Math.max(0, Math.min(100, opacity)),
                  showTimes == null || showTimes,
                  Boolean.TRUE.equals(showDays),
                  showCategory == null || showCategory));
        },
        callback::onError);
  }

  public void writeThemeColor(@Nullable String color) {
    writeString(SchedulePreferences.THEME_COLOR, color);
  }

  public void writeBackgroundUri(@Nullable String uri) {
    writeString(SchedulePreferences.TIMETABLE_BACKGROUND_URI, uri);
  }

  public void writeBackgroundBlur(int blur) {
    writeInt(SchedulePreferences.TIMETABLE_BACKGROUND_BLUR, Math.max(0, Math.min(24, blur)));
  }

  public void writeBackgroundOpacity(int opacity) {
    writeInt(SchedulePreferences.TIMETABLE_BACKGROUND_OPACITY, Math.max(0, Math.min(100, opacity)));
  }

  public void writeShowPeriodTimes(boolean show) {
    writeBoolean(SchedulePreferences.SHOW_PERIOD_TIMES, show);
  }

  public void writeShowDayNumbers(boolean show) {
    writeBoolean(SchedulePreferences.SHOW_DAY_NUMBERS, show);
  }

  public void writeShowCourseCategory(boolean show) {
    writeBoolean(SchedulePreferences.SHOW_COURSE_CATEGORY, show);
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
            } catch (Exception error) {
              reportWriteFailure(error);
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
    } catch (Exception error) {
      reportWriteFailure(error);
    }
  }

  public void writeActiveTimetableId(long timetableId) {
    try {
      executor.execute(() -> writeActiveTimetableIdAndWait(timetableId));
    } catch (RejectedExecutionException ignored) {
      // The owning ViewModel may have already been cleared.
    }
  }

  public void writeActiveTimetableIdAndWait(long timetableId) {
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
    } catch (Exception error) {
      reportWriteFailure(error);
      throw new IllegalStateException("Unable to persist active timetable", error);
    }
  }

  public void writeLastViewedWeek(int weekNumber) {
    writeInt(SchedulePreferences.LAST_VIEWED_WEEK, Math.max(1, weekNumber));
  }

  public void writeShowAllCourses(boolean showAllCourses) {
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
                      mutablePreferences.set(SchedulePreferences.SHOW_ALL_COURSES, showAllCourses);
                      return mutablePreferences.toPreferences();
                    }
                  });
            } catch (Exception error) {
              reportWriteFailure(error);
            }
          });
    } catch (RejectedExecutionException ignored) {
      // The owning ViewModel may have already been cleared.
    }
  }

  public void writeClassReminderMinutes(int minutes) {
    writeInt(
        SchedulePreferences.CLASS_REMINDER_MINUTES,
        SchedulePreferences.normalizeClassReminderMinutes(minutes));
  }

  public void writeClassReminderMinutesAndWait(int minutes) {
    int normalized = SchedulePreferences.normalizeClassReminderMinutes(minutes);
    try {
      update(
          new Function2<Preferences, Continuation<? super Preferences>, Object>() {
            @Override
            public Object invoke(
                Preferences preferences, Continuation<? super Preferences> continuation) {
              MutablePreferences mutablePreferences = preferences.toMutablePreferences();
              mutablePreferences.set(SchedulePreferences.CLASS_REMINDER_MINUTES, normalized);
              return mutablePreferences.toPreferences();
            }
          });
    } catch (Exception error) {
      reportWriteFailure(error);
      throw new IllegalStateException("Unable to persist class reminder minutes", error);
    }
  }

  public void close() {
    if (executorService != null) {
      executorService.shutdownNow();
    }
  }

  private void writeString(
      @androidx.annotation.NonNull Preferences.Key<String> key, @Nullable String value) {
    writePreference(
        preferences -> {
          MutablePreferences mutablePreferences = preferences.toMutablePreferences();
          if (value == null || value.trim().isEmpty()) {
            mutablePreferences.remove(key);
          } else {
            mutablePreferences.set(key, value);
          }
          return mutablePreferences.toPreferences();
        });
  }

  private void writeInt(@androidx.annotation.NonNull Preferences.Key<Integer> key, int value) {
    writePreference(
        preferences -> {
          MutablePreferences mutablePreferences = preferences.toMutablePreferences();
          mutablePreferences.set(key, value);
          return mutablePreferences.toPreferences();
        });
  }

  private void writeBoolean(
      @androidx.annotation.NonNull Preferences.Key<Boolean> key, boolean value) {
    writePreference(
        preferences -> {
          MutablePreferences mutablePreferences = preferences.toMutablePreferences();
          mutablePreferences.set(key, value);
          return mutablePreferences.toPreferences();
        });
  }

  private void writePreference(java.util.function.Function<Preferences, Preferences> transform) {
    try {
      executor.execute(
          () -> {
            try {
              update(
                  new Function2<Preferences, Continuation<? super Preferences>, Object>() {
                    @Override
                    public Object invoke(
                        Preferences preferences, Continuation<? super Preferences> continuation) {
                      return transform.apply(preferences);
                    }
                  });
            } catch (Exception error) {
              reportWriteFailure(error);
            }
          });
    } catch (RejectedExecutionException ignored) {
      // The owning screen may have already been destroyed.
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
