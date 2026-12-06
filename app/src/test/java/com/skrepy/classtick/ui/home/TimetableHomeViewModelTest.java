package com.skrepy.classtick.ui.home;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import androidx.annotation.Nullable;
import androidx.arch.core.executor.testing.InstantTaskExecutorRule;
import com.skrepy.classtick.data.home.ScheduleEntry;
import com.skrepy.classtick.data.home.TimetableHomeRepository;
import com.skrepy.classtick.data.home.TimetableHomeSnapshot;
import com.skrepy.classtick.data.local.TimetableEntity;
import com.skrepy.classtick.data.preferences.SchedulePreferencesStore;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.Executor;
import org.junit.Rule;
import org.junit.Test;

public class TimetableHomeViewModelTest {
  @Rule
  public final InstantTaskExecutorRule instantTaskExecutorRule = new InstantTaskExecutorRule();

  private static final Executor DIRECT_EXECUTOR = Runnable::run;
  private static final Clock FIXED_CLOCK =
      Clock.fixed(Instant.parse("2026-03-16T08:00:00Z"), ZoneId.of("UTC"));

  @Test
  public void weekNavigationClampsAtBothTimetableBoundaries() {
    TimetableHomeViewModel viewModel =
        newViewModel(snapshotForWeek(2, 2, twoEntries()), new PreferencesWithWeek(2));

    viewModel.load();
    viewModel.previousWeek();
    viewModel.previousWeek();
    assertEquals(1, ((TimetableHomeUiState.Ready) viewModel.getUiState().getValue()).currentWeek);

    viewModel.nextWeek();
    viewModel.nextWeek();
    assertEquals(2, ((TimetableHomeUiState.Ready) viewModel.getUiState().getValue()).currentWeek);
  }

  @Test
  public void weekNavigationKeepsTheResolvedActiveTimetable() {
    List<Long> requestedTimetableIds = new java.util.ArrayList<>();
    TimetableHomeViewModel viewModel =
        new TimetableHomeViewModel(
            (preferredTimetableId, requestedWeek) -> {
              requestedTimetableIds.add(preferredTimetableId);
              return snapshotForWeek(requestedWeek, 16, twoEntries());
            },
            new PreferencesWithWeek(1),
            DIRECT_EXECUTOR,
            FIXED_CLOCK);

    viewModel.load();
    viewModel.nextWeek();

    assertEquals(Arrays.asList(1L, 1L), requestedTimetableIds);
  }

  @Test
  public void missingActiveIdDoesNotPersistAResolvedFallback() {
    PreferencesWithWeek preferences = new PreferencesWithWeek(null, null);
    TimetableHomeViewModel viewModel =
        new TimetableHomeViewModel(
            (preferredTimetableId, requestedWeek) ->
                new TimetableHomeSnapshot(
                    snapshotForWeek(requestedWeek, 16, twoEntries()).timetable,
                    requestedWeek,
                    twoEntries(),
                    true),
            preferences,
            DIRECT_EXECUTOR,
            FIXED_CLOCK);

    viewModel.load();

    assertEquals(null, preferences.writtenTimetableId);
  }

  @Test
  public void readyStateGroupsMeetingsByDayAndPreservesCourseIdentity() {
    TimetableHomeViewModel viewModel =
        newViewModel(snapshotForWeek(2, 16, twoEntries()), new PreferencesWithWeek(2));

    viewModel.load();

    TimetableHomeUiState.Ready state =
        (TimetableHomeUiState.Ready) viewModel.getUiState().getValue();
    assertEquals(1, state.days.get(1).size());
    assertEquals(1, state.days.get(4).size());
    assertEquals(42L, state.days.get(1).get(0).courseId);
    assertEquals(42L, state.days.get(4).get(0).courseId);
  }

  @Test
  public void emptySnapshotProducesEmptyWeekState() {
    TimetableHomeViewModel viewModel =
        newViewModel(snapshotForWeek(3, 16, Collections.emptyList()), new PreferencesWithWeek(3));

    viewModel.load();

    TimetableHomeUiState state = viewModel.getUiState().getValue();
    assertTrue(state instanceof TimetableHomeUiState.EmptyWeek);
    assertEquals(3, ((TimetableHomeUiState.EmptyWeek) state).currentWeek);
  }

  @Test
  public void missingTimetableProducesNoActiveTimetableState() {
    TimetableHomeViewModel viewModel =
        newViewModel(
            new TimetableHomeSnapshot(null, 1, Collections.emptyList(), false),
            new PreferencesWithWeek(null));

    viewModel.load();

    assertTrue(viewModel.getUiState().getValue() instanceof TimetableHomeUiState.NoActiveTimetable);
  }

  @Test
  public void missingAndOutOfRangeStartDatesClampDerivedWeek() {
    TimetableHomeViewModel missingDate =
        newViewModel(
            snapshotWithStartDate(1, 16, twoEntries(), null), new PreferencesWithWeek(null));
    missingDate.load();
    assertEquals(1, ((TimetableHomeUiState.Ready) missingDate.getUiState().getValue()).currentWeek);

    TimetableHomeViewModel futureDate =
        newViewModel(
            snapshotWithStartDate(1, 16, twoEntries(), "2027-01-01"),
            new PreferencesWithWeek(null));
    futureDate.load();
    assertEquals(1, ((TimetableHomeUiState.Ready) futureDate.getUiState().getValue()).currentWeek);

    TimetableHomeViewModel oldDate =
        newViewModel(
            snapshotWithStartDate(1, 16, twoEntries(), "2020-01-01"),
            new PreferencesWithWeek(null));
    oldDate.load();
    assertEquals(16, ((TimetableHomeUiState.Ready) oldDate.getUiState().getValue()).currentWeek);
  }

  @Test
  public void repositoryFailureProducesRetryableErrorWithoutStaleRows() {
    TimetableHomeViewModel viewModel =
        new TimetableHomeViewModel(
            (preferredTimetableId, requestedWeek) -> {
              throw new IllegalStateException("database unavailable");
            },
            new PreferencesWithWeek(1),
            DIRECT_EXECUTOR,
            FIXED_CLOCK);

    viewModel.load();

    TimetableHomeUiState.Error error =
        (TimetableHomeUiState.Error) viewModel.getUiState().getValue();
    assertTrue(error.canRetry);
    assertTrue(error.message.contains("database unavailable"));
  }

  @Test
  public void loadingAWeekPersistsLastViewedWeek() {
    PreferencesWithWeek preferences = new PreferencesWithWeek(1);
    TimetableHomeViewModel viewModel =
        newViewModel(snapshotForWeek(1, 16, twoEntries()), preferences);

    viewModel.load();
    viewModel.nextWeek();

    assertEquals(Integer.valueOf(2), preferences.writtenWeek);
  }

  @Test
  public void showAllCoursesUsesRepositoryAllWeeksLoader() {
    final int[] allLoads = {0};
    TimetableHomeRepository.Loader loader =
        new TimetableHomeRepository.Loader() {
          @Override
          public TimetableHomeSnapshot load(
              @Nullable Long preferredTimetableId, int requestedWeek) {
            return snapshotForWeek(requestedWeek, 16, twoEntries());
          }

          @Override
          public TimetableHomeSnapshot loadAll(
              @Nullable Long preferredTimetableId, int requestedWeek) {
            allLoads[0]++;
            return snapshotForWeek(requestedWeek, 16, twoEntries());
          }
        };
    TimetableHomeViewModel viewModel =
        new TimetableHomeViewModel(
            loader, new PreferencesWithWeek(1), DIRECT_EXECUTOR, FIXED_CLOCK);

    viewModel.load();
    viewModel.setShowAllCourses(true);

    assertTrue(viewModel.isShowingAllCourses());
    assertEquals(1, allLoads[0]);
  }

  @Test
  public void showAllCoursesPreferenceIsRestoredOnReload() {
    PreferencesWithWeek preferences = new PreferencesWithWeek(1);
    TimetableHomeViewModel viewModel =
        newViewModel(snapshotForWeek(1, 16, twoEntries()), preferences);

    viewModel.load();
    viewModel.setShowAllCourses(true);
    assertTrue(viewModel.isShowingAllCourses());

    TimetableHomeViewModel reloaded =
        newViewModel(snapshotForWeek(1, 16, twoEntries()), preferences);
    reloaded.load();

    assertTrue(reloaded.isShowingAllCourses());
  }

  private static TimetableHomeViewModel newViewModel(
      TimetableHomeSnapshot snapshot, PreferencesWithWeek preferences) {
    TimetableHomeRepository.Loader loader =
        (preferredTimetableId, requestedWeek) -> {
          if (snapshot.timetable == null) {
            return snapshot;
          }
          return snapshotWithStartDate(
              requestedWeek,
              snapshot.timetable.totalWeeks,
              snapshot.entries,
              snapshot.timetable.startDate);
        };
    return new TimetableHomeViewModel(loader, preferences, DIRECT_EXECUTOR, FIXED_CLOCK);
  }

  private static TimetableHomeSnapshot snapshotForWeek(
      int week, int totalWeeks, List<ScheduleEntry> entries) {
    return snapshotWithStartDate(week, totalWeeks, entries, "2026-02-23");
  }

  private static TimetableHomeSnapshot snapshotWithStartDate(
      int week, int totalWeeks, List<ScheduleEntry> entries, @Nullable String startDate) {
    return new TimetableHomeSnapshot(
        new TimetableEntity(
            1, "当前课表", null, startDate, totalWeeks, 1, null, null, false, null, null, 1L, 1L),
        week,
        entries,
        false);
  }

  private static List<ScheduleEntry> twoEntries() {
    return Arrays.asList(
        new ScheduleEntry(
            42L,
            "概率论",
            "#4A90E2",
            null,
            "A101",
            null,
            2,
            2,
            "PERIODS",
            1,
            2,
            null,
            null,
            "第1节–第2节",
            "08:00–09:40"),
        new ScheduleEntry(
            42L,
            "概率论",
            "#4A90E2",
            null,
            "B202",
            null,
            2,
            5,
            "CLOCK_RANGE",
            null,
            null,
            "14:00",
            "14:50",
            null,
            "14:00–14:50"));
  }

  private static final class PreferencesWithWeek extends SchedulePreferencesStore {
    @Nullable private final Integer week;
    @Nullable private final Long timetableId;

    @Nullable private Long writtenTimetableId;
    @Nullable private Integer writtenWeek;
    private boolean showAllCourses;

    private PreferencesWithWeek(@Nullable Integer week) {
      this(1L, week);
    }

    private PreferencesWithWeek(@Nullable Long timetableId, @Nullable Integer week) {
      this.week = week;
      this.timetableId = timetableId;
    }

    @Override
    public void readActiveTimetableId(ActiveTimetableCallback callback) {
      callback.onLoaded(timetableId);
    }

    @Override
    public void readLastViewedWeek(LastViewedWeekCallback callback) {
      callback.onLoaded(week);
    }

    @Override
    public void writeActiveTimetableId(long timetableId) {
      writtenTimetableId = timetableId;
    }

    @Override
    public void writeActiveTimetableIdAndWait(long timetableId) {
      writtenTimetableId = timetableId;
    }

    @Override
    public void writeLastViewedWeek(int weekNumber) {
      writtenWeek = weekNumber;
    }

    @Override
    public void readShowAllCourses(ShowAllCoursesCallback callback) {
      callback.onLoaded(showAllCourses);
    }

    @Override
    public void writeShowAllCourses(boolean showAllCourses) {
      this.showAllCourses = showAllCourses;
    }
  }
}
