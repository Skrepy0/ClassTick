package com.skrepy.classtick.ui.home;

import android.content.Context;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;
import androidx.lifecycle.ViewModelProvider;
import com.skrepy.classtick.data.home.ScheduleEntry;
import com.skrepy.classtick.data.home.TimetableHomeRepository;
import com.skrepy.classtick.data.home.TimetableHomeSnapshot;
import com.skrepy.classtick.data.local.ScheduleDatabase;
import com.skrepy.classtick.data.preferences.SchedulePreferencesStore;
import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executor;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;

public final class TimetableHomeViewModel extends ViewModel {
  private final TimetableHomeRepository.Loader repository;
  private final TimetableHomeRepository.Creator creator;
  private final SchedulePreferencesStore preferencesStore;
  private final Executor executor;
  private final Clock clock;
  private final MutableLiveData<TimetableHomeUiState> uiState =
      new MutableLiveData<>(new TimetableHomeUiState.Loading());
  private int currentWeek = 1;
  private int totalWeeks = 1;
  @Nullable private Long activeTimetableId;
  @Nullable private String activeStartDate;
  private boolean showAllCourses;
  private boolean showAllCoursesLoaded;
  private int loadGeneration;
  private boolean cleared;

  private boolean isCurrent(int generation) {
    return !cleared && generation == loadGeneration;
  }

  public TimetableHomeViewModel(
      TimetableHomeRepository repository,
      SchedulePreferencesStore preferencesStore,
      Executor executor,
      Clock clock) {
    this(
        new TimetableHomeRepository.Loader() {
          @Override
          public TimetableHomeSnapshot load(
              @Nullable Long preferredTimetableId, int requestedWeek) {
            return repository.load(preferredTimetableId, requestedWeek);
          }

          @Override
          public TimetableHomeSnapshot loadAll(
              @Nullable Long preferredTimetableId, int requestedWeek) {
            return repository.loadAll(preferredTimetableId, requestedWeek);
          }
        },
        repository::createTimetable,
        preferencesStore,
        executor,
        clock);
  }

  public TimetableHomeViewModel(
      TimetableHomeRepository.Loader repository,
      SchedulePreferencesStore preferencesStore,
      Executor executor,
      Clock clock) {
    this(
        repository,
        (name, startDate, totalWeeks) -> {
          throw new UnsupportedOperationException("Timetable creation is unavailable");
        },
        preferencesStore,
        executor,
        clock);
  }

  private TimetableHomeViewModel(
      TimetableHomeRepository.Loader repository,
      TimetableHomeRepository.Creator creator,
      SchedulePreferencesStore preferencesStore,
      Executor executor,
      Clock clock) {
    this.repository = repository;
    this.creator = creator;
    this.preferencesStore = preferencesStore;
    this.executor = executor;
    this.clock = clock;
  }

  public LiveData<TimetableHomeUiState> getUiState() {
    return uiState;
  }

  public boolean isShowingAllCourses() {
    return showAllCourses;
  }

  @Nullable
  public Long getActiveTimetableId() {
    return activeTimetableId;
  }

  public void setShowAllCourses(boolean showAll) {
    if (cleared || (showAllCoursesLoaded && showAllCourses == showAll)) {
      return;
    }
    showAllCourses = showAll;
    showAllCoursesLoaded = true;
    preferencesStore.writeShowAllCourses(showAll);
    if (activeTimetableId == null) {
      load();
    } else {
      loadForWeek(currentWeek);
    }
  }

  public void load() {
    if (cleared) {
      return;
    }
    final int generation = ++loadGeneration;
    publish(new TimetableHomeUiState.Loading());
    preferencesStore.readActiveTimetableId(
        new SchedulePreferencesStore.ActiveTimetableCallback() {
          @Override
          public void onLoaded(@Nullable Long timetableId) {
            if (!isCurrent(generation)) {
              return;
            }
            preferencesStore.readLastViewedWeek(
                new SchedulePreferencesStore.LastViewedWeekCallback() {
                  @Override
                  public void onLoaded(@Nullable Integer weekNumber) {
                    if (!isCurrent(generation)) return;
                    if (showAllCoursesLoaded) {
                      loadSnapshot(timetableId, weekNumber, generation);
                      return;
                    }
                    preferencesStore.readShowAllCourses(
                        new SchedulePreferencesStore.ShowAllCoursesCallback() {
                          @Override
                          public void onLoaded(boolean persistedShowAllCourses) {
                            if (isCurrent(generation)) {
                              showAllCourses = persistedShowAllCourses;
                              showAllCoursesLoaded = true;
                              loadSnapshot(timetableId, weekNumber, generation);
                            }
                          }

                          @Override
                          public void onError(Throwable error) {
                            if (isCurrent(generation)) publishError(error);
                          }
                        });
                  }

                  @Override
                  public void onError(Throwable error) {
                    if (isCurrent(generation)) publishError(error);
                  }
                });
          }

          @Override
          public void onError(Throwable error) {
            if (isCurrent(generation)) publishError(error);
          }
        });
  }

  public void previousWeek() {
    if (cleared) {
      return;
    }
    if (currentWeek > 1) {
      loadForWeek(currentWeek - 1);
    } else {
      loadForWeek(1);
    }
  }

  public void nextWeek() {
    if (cleared) {
      return;
    }
    loadForWeek(Math.min(totalWeeks, currentWeek + 1));
  }

  public void retry() {
    if (!cleared) {
      load();
    }
  }

  public void goToCurrentWeek() {
    if (cleared || activeTimetableId == null) {
      return;
    }
    loadForWeek(deriveCurrentWeek(activeStartDate, totalWeeks));
  }

  public void createTimetable(String name) {
    if (cleared) {
      return;
    }
    execute(
        () -> {
          try {
            LocalDate firstWeek = LocalDate.now(clock).with(DayOfWeek.MONDAY);
            long timetableId = creator.createTimetable(name, firstWeek.toString(), 18);
            preferencesStore.writeActiveTimetableIdAndWait(timetableId);
            load();
          } catch (Throwable error) {
            publishError(error);
          }
        });
  }

  public static ViewModelProvider.Factory factory(Context context) {
    ScheduleDatabase database = ScheduleDatabase.getInstance(context);
    SchedulePreferencesStore preferencesStore = new SchedulePreferencesStore(context);
    TimetableHomeRepository repository = new TimetableHomeRepository(database.scheduleDao());
    Executor executor = Executors.newSingleThreadExecutor();
    return new Factory(repository, preferencesStore, executor, Clock.systemDefaultZone());
  }

  private void loadSnapshot(
      @Nullable Long timetableId, @Nullable Integer persistedWeek, int generation) {
    if (!isCurrent(generation)) {
      return;
    }
    execute(
        () -> {
          try {
            if (!isCurrent(generation)) return;
            TimetableHomeSnapshot initial =
                loadFromRepository(timetableId, persistedWeek == null ? 1 : persistedWeek);
            if (initial.timetable == null) {
              if (isCurrent(generation)) publishSnapshot(initial);
              return;
            }
            int requestedWeek =
                persistedWeek == null
                    ? deriveCurrentWeek(initial.timetable.startDate, initial.timetable.totalWeeks)
                    : persistedWeek;
            TimetableHomeSnapshot snapshot =
                requestedWeek == initial.weekNumber
                    ? initial
                    : loadFromRepository(timetableId, requestedWeek);
            if (!isCurrent(generation)) return;
            if (snapshot.replacedPreferredTimetable
                && snapshot.timetable != null
                && timetableId != null) {
              preferencesStore.writeActiveTimetableIdAndWait(snapshot.timetable.id);
            }
            publishSnapshot(snapshot);
          } catch (Throwable error) {
            if (isCurrent(generation)) publishError(error);
          }
        });
  }

  private void loadForWeek(int requestedWeek) {
    if (cleared) {
      return;
    }
    final int generation = ++loadGeneration;
    execute(
        () -> {
          try {
            if (!isCurrent(generation)) return;
            TimetableHomeSnapshot snapshot = loadFromRepository(activeTimetableId, requestedWeek);
            if (isCurrent(generation)) publishSnapshot(snapshot);
          } catch (Throwable error) {
            if (isCurrent(generation)) publishError(error);
          }
        });
  }

  private TimetableHomeSnapshot loadFromRepository(@Nullable Long timetableId, int requestedWeek) {
    return showAllCourses
        ? repository.loadAll(timetableId, requestedWeek)
        : repository.load(timetableId, requestedWeek);
  }

  private void execute(Runnable task) {
    try {
      executor.execute(task);
    } catch (RejectedExecutionException ignored) {
      cleared = true;
    }
  }

  @Override
  protected void onCleared() {
    cleared = true;
    preferencesStore.close();
    if (executor instanceof ExecutorService) {
      ((ExecutorService) executor).shutdownNow();
    }
    super.onCleared();
  }

  private int deriveCurrentWeek(String startDate, int timetableTotalWeeks) {
    if (startDate == null || startDate.trim().isEmpty()) {
      return 1;
    }
    try {
      LocalDate firstWeek = LocalDate.parse(startDate);
      LocalDate today = LocalDate.now(clock);
      long weeksSinceStart = ChronoUnit.WEEKS.between(firstWeek, today);
      int derivedWeek = (int) Math.max(1, weeksSinceStart + 1);
      return Math.min(derivedWeek, Math.max(1, timetableTotalWeeks));
    } catch (DateTimeParseException error) {
      return 1;
    }
  }

  private void publishSnapshot(TimetableHomeSnapshot snapshot) {
    if (snapshot.timetable == null) {
      activeTimetableId = null;
      activeStartDate = null;
      currentWeek = 1;
      totalWeeks = 1;
      publish(new TimetableHomeUiState.NoActiveTimetable());
      return;
    }
    activeTimetableId = snapshot.timetable.id;
    activeStartDate = snapshot.timetable.startDate;
    currentWeek = snapshot.weekNumber;
    totalWeeks = Math.max(1, snapshot.timetable.totalWeeks);
    preferencesStore.writeLastViewedWeek(currentWeek);
    if (snapshot.entries.isEmpty()) {
      publish(
          new TimetableHomeUiState.EmptyWeek(
              snapshot.timetable.name,
              snapshot.timetable.startDate,
              currentWeek,
              totalWeeks,
              snapshot.presetPeriods));
      return;
    }
    List<List<ScheduleEntry>> days = new ArrayList<>();
    for (int day = 1; day <= 7; day++) {
      List<ScheduleEntry> dayEntries = new ArrayList<>();
      for (ScheduleEntry entry : snapshot.entries) {
        if (entry.dayOfWeek == day) {
          dayEntries.add(entry);
        }
      }
      days.add(dayEntries);
    }
    publish(
        new TimetableHomeUiState.Ready(
            snapshot.timetable.name,
            snapshot.timetable.startDate,
            currentWeek,
            totalWeeks,
            days,
            snapshot.presetPeriods));
  }

  private void publishError(Throwable error) {
    String message = error.getMessage();
    publish(
        new TimetableHomeUiState.Error(
            message == null ? error.getClass().getSimpleName() : message, true));
  }

  private void publish(TimetableHomeUiState state) {
    if (!cleared) {
      uiState.postValue(state);
    }
  }

  public static final class Factory implements ViewModelProvider.Factory {
    private final TimetableHomeRepository repository;
    private final SchedulePreferencesStore preferencesStore;
    private final Executor executor;
    private final Clock clock;

    public Factory(
        TimetableHomeRepository repository,
        SchedulePreferencesStore preferencesStore,
        Executor executor,
        Clock clock) {
      this.repository = repository;
      this.preferencesStore = preferencesStore;
      this.executor = executor;
      this.clock = clock;
    }

    @Override
    @SuppressWarnings("unchecked")
    public <T extends ViewModel> T create(Class<T> modelClass) {
      if (!modelClass.isAssignableFrom(TimetableHomeViewModel.class)) {
        throw new IllegalArgumentException("Unsupported ViewModel: " + modelClass.getName());
      }
      return (T) new TimetableHomeViewModel(repository, preferencesStore, executor, clock);
    }
  }
}
